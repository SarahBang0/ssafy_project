package com.ssafy.bidalarm.watch.service;

import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.plan.mapper.ChecklistMapper;
import com.ssafy.bidalarm.watch.domain.GeneratedWatchId;
import com.ssafy.bidalarm.watch.domain.WatchRef;
import com.ssafy.bidalarm.watch.dto.WatchAddResponse;
import com.ssafy.bidalarm.watch.dto.WatchMemoRequest;
import com.ssafy.bidalarm.watch.dto.WatchMemoResponse;
import com.ssafy.bidalarm.watch.mapper.WatchMapper;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 공고·사전규격 찜·해제와 메모. FR-WATCH-01.1·01.2
 *
 * <p>일부러 {@code @Transactional}을 붙이지 않는다. 붙이면 MySQL(기본 격리 수준 REPEATABLE READ)에서 UK 충돌 뒤의 다시 읽기가 첫
 * SELECT 때의 스냅샷을 봐서, 동시 요청이 방금 넣은 행이 보이지 않고 500이 난다. 테스트 H2는 READ COMMITTED라 {@code
 * WatchAddRaceTest}·{@code WatchPreSpecAddRaceTest}로는 잡히지 않으니 이 주석이 안전장치다 (#302 리뷰).
 *
 * <p>찜 INSERT와 기본 체크리스트 항목 INSERT 둘만 {@link TransactionTemplate}으로 묶어, 항목 저장이 실패하면 찜도 남기지 않는다. 조회와
 * 충돌 뒤 다시 읽기는 트랜잭션 밖에 둔다 (FR-PLAN-02.5).
 */
@Service
public class WatchService {

  private static final int MAX_MEMO_LENGTH = 2000;
  private static final String STAGE_NOTICE = "NOTICE";
  private static final String STAGE_PRE_SPEC = "PRE_SPEC";

  private final WatchMapper mapper;
  private final ChecklistMapper checklistMapper;
  private final TransactionTemplate transactionTemplate;

  public WatchService(
      WatchMapper mapper,
      ChecklistMapper checklistMapper,
      PlatformTransactionManager transactionManager) {
    this.mapper = mapper;
    this.checklistMapper = checklistMapper;
    this.transactionTemplate = new TransactionTemplate(transactionManager);
  }

  /** 찜할 대상 한 건. 공고와 사전규격이 같은 찜 흐름을 쓰도록 종류별 조회·확인·추가만 담는다. */
  private record AddTarget(
      Supplier<WatchRef> find,
      BooleanSupplier exists,
      ErrorCode notFound,
      Consumer<GeneratedWatchId> insert,
      String stage) {}

  public WatchAddResult addBidWatch(AuthMember member, String rawBidNo) {
    String bidNo = WatchNumbers.normalize(rawBidNo);
    return addWatch(
        new AddTarget(
            () -> mapper.findByCompanyAndBidNo(member.companyId(), bidNo),
            () -> mapper.existsBid(bidNo),
            ErrorCode.BID_NOT_FOUND,
            generated ->
                mapper.insertBidWatch(member.companyId(), bidNo, member.memberId(), generated),
            STAGE_NOTICE));
  }

  public WatchAddResult addPreSpecWatch(AuthMember member, String rawPreSpecNo) {
    String preSpecNo = WatchNumbers.normalize(rawPreSpecNo);
    return addWatch(
        new AddTarget(
            () -> mapper.findByCompanyAndPreSpecNo(member.companyId(), preSpecNo),
            () -> mapper.existsPreSpec(preSpecNo),
            ErrorCode.PRE_SPEC_NOT_FOUND,
            generated ->
                mapper.insertPreSpecWatch(
                    member.companyId(), preSpecNo, member.memberId(), generated),
            STAGE_PRE_SPEC));
  }

  /** 찜 흐름: 조회 → 대상 있는지 → INSERT. UK 충돌이면 동시 요청이 먼저 넣은 것이니 다시 읽어 200으로 답한다. */
  private WatchAddResult addWatch(AddTarget target) {
    WatchRef existing = target.find().get();
    if (existing != null) {
      return existed(existing);
    }
    if (!target.exists().getAsBoolean()) {
      throw new BusinessException(target.notFound());
    }
    GeneratedWatchId generated = new GeneratedWatchId();
    try {
      // 찜 INSERT와 기본 항목 INSERT 둘만 한 트랜잭션이다. catch는 트랜잭션 밖이라 다시 읽기는 새 스냅샷을 본다.
      transactionTemplate.executeWithoutResult(
          status -> {
            target.insert().accept(generated);
            checklistMapper.insertDefaultItems(generated.getId());
          });
    } catch (DuplicateKeyException e) {
      // 동시 요청이 먼저 넣었다: 그 행을 다시 읽어 200으로 답한다.
      WatchRef winner = target.find().get();
      if (winner == null) {
        throw e;
      }
      return existed(winner);
    }
    return new WatchAddResult(new WatchAddResponse(generated.getId(), target.stage()), true);
  }

  public void removeBidWatch(AuthMember member, String rawBidNo) {
    mapper.deleteByCompanyAndBidNo(member.companyId(), WatchNumbers.normalize(rawBidNo));
  }

  public void removePreSpecWatch(AuthMember member, String rawPreSpecNo) {
    mapper.deleteByCompanyAndPreSpecNo(member.companyId(), WatchNumbers.normalize(rawPreSpecNo));
  }

  private WatchAddResult existed(WatchRef ref) {
    return new WatchAddResult(new WatchAddResponse(ref.id(), ref.status()), false);
  }

  /** 공고 찜 메모 변경·삭제. FR-WATCH-02.1 */
  public WatchMemoResponse updateBidMemo(
      AuthMember member, String rawBidNo, WatchMemoRequest request) {
    String bidNo = WatchNumbers.normalize(rawBidNo);
    String memo = cleanMemo(request);
    return saveMemo(member, mapper.findByCompanyAndBidNo(member.companyId(), bidNo), memo);
  }

  /** 사전규격 찜 메모 변경·삭제. FR-WATCH-02.1 */
  public WatchMemoResponse updatePreSpecMemo(
      AuthMember member, String rawPreSpecNo, WatchMemoRequest request) {
    String preSpecNo = WatchNumbers.normalize(rawPreSpecNo);
    String memo = cleanMemo(request);
    return saveMemo(member, mapper.findByCompanyAndPreSpecNo(member.companyId(), preSpecNo), memo);
  }

  private WatchMemoResponse saveMemo(AuthMember member, WatchRef watch, String memo) {
    if (watch == null) {
      throw new BusinessException(ErrorCode.WATCH_NOT_FOUND);
    }
    // 조회와 수정 사이에 해제됐으면 0행이다 (#304 약속).
    if (mapper.updateMemo(watch.id(), member.memberId(), memo) == 0) {
      throw new BusinessException(ErrorCode.WATCH_NOT_FOUND);
    }
    return new WatchMemoResponse(watch.id(), memo);
  }

  /** 본문 검사와 메모 정리(조회 전에 400을 내려고 먼저 한다). 비면 null(삭제), 2000자(코드포인트) 초과면 400. */
  private String cleanMemo(WatchMemoRequest request) {
    if (!request.hasValidMemo()) {
      throw new BusinessException(ErrorCode.INVALID_INPUT);
    }
    String text = request.text();
    if (text == null) {
      return null;
    }
    String cleaned = text.strip();
    if (cleaned.isEmpty()) {
      return null;
    }
    if (cleaned.codePointCount(0, cleaned.length()) > MAX_MEMO_LENGTH) {
      throw new BusinessException(ErrorCode.INVALID_INPUT, "메모는 2000자까지 쓸 수 있어요");
    }
    return cleaned;
  }
}
