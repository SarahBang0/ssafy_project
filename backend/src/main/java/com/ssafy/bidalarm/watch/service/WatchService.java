package com.ssafy.bidalarm.watch.service;

import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.watch.domain.GeneratedWatchId;
import com.ssafy.bidalarm.watch.domain.WatchRef;
import com.ssafy.bidalarm.watch.dto.WatchAddResponse;
import com.ssafy.bidalarm.watch.dto.WatchMemoRequest;
import com.ssafy.bidalarm.watch.dto.WatchMemoResponse;
import com.ssafy.bidalarm.watch.mapper.WatchMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

/**
 * 공고 찜·해제. FR-WATCH-01.1
 *
 * <p>일부러 {@code @Transactional}을 붙이지 않는다. 붙이면 MySQL(기본 격리 수준 REPEATABLE READ)에서 UK 충돌 뒤의 다시 읽기가 첫
 * SELECT 때의 스냅샷을 봐서, 동시 요청이 방금 넣은 행이 보이지 않고 500이 난다. 테스트 H2는 READ COMMITTED라 {@code
 * WatchAddRaceTest}로는 잡히지 않으니 이 주석이 안전장치다 (#302 리뷰).
 */
@Service
public class WatchService {

  private static final int MAX_MEMO_LENGTH = 2000;
  private static final String STAGE_NOTICE = "NOTICE";

  private final WatchMapper mapper;

  public WatchService(WatchMapper mapper) {
    this.mapper = mapper;
  }

  public WatchAddResult addBidWatch(AuthMember member, String rawBidNo) {
    String bidNo = WatchNumbers.normalize(rawBidNo);
    WatchRef existing = mapper.findByCompanyAndBidNo(member.companyId(), bidNo);
    if (existing != null) {
      return existed(existing);
    }
    if (!mapper.existsBid(bidNo)) {
      throw new BusinessException(ErrorCode.BID_NOT_FOUND);
    }
    GeneratedWatchId generated = new GeneratedWatchId();
    try {
      mapper.insertBidWatch(member.companyId(), bidNo, member.memberId(), generated);
    } catch (DuplicateKeyException e) {
      // 동시 요청이 먼저 넣었다: 그 행을 다시 읽어 200으로 답한다.
      WatchRef winner = mapper.findByCompanyAndBidNo(member.companyId(), bidNo);
      if (winner == null) {
        throw e;
      }
      return existed(winner);
    }
    return new WatchAddResult(new WatchAddResponse(generated.getId(), STAGE_NOTICE), true);
  }

  public void removeBidWatch(AuthMember member, String rawBidNo) {
    mapper.deleteByCompanyAndBidNo(member.companyId(), WatchNumbers.normalize(rawBidNo));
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
    mapper.updateMemo(watch.id(), member.memberId(), memo);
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
