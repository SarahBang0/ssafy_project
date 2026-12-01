package com.ssafy.bidalarm.watch.service;

import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.watch.domain.GeneratedWatchId;
import com.ssafy.bidalarm.watch.domain.WatchRef;
import com.ssafy.bidalarm.watch.dto.WatchAddResponse;
import com.ssafy.bidalarm.watch.mapper.WatchMapper;
import java.util.Locale;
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

  private static final int MAX_BID_NO_LENGTH = 20;
  private static final String STAGE_NOTICE = "NOTICE";

  private final WatchMapper mapper;

  public WatchService(WatchMapper mapper) {
    this.mapper = mapper;
  }

  public WatchAddResult addBidWatch(AuthMember member, String rawBidNo) {
    String bidNo = normalize(rawBidNo);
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
    mapper.deleteByCompanyAndBidNo(member.companyId(), normalize(rawBidNo));
  }

  private WatchAddResult existed(WatchRef ref) {
    return new WatchAddResult(new WatchAddResponse(ref.id(), ref.status()), false);
  }

  /** 앞뒤 공백(전각 포함) 제거, 비거나 20자 초과면 400, 대문자 변환. BidNoticeFinder와 같은 규칙. */
  private String normalize(String bidNo) {
    if (bidNo == null) {
      throw new BusinessException(ErrorCode.INVALID_INPUT);
    }
    String cleaned = bidNo.strip();
    if (cleaned.isEmpty() || cleaned.length() > MAX_BID_NO_LENGTH) {
      throw new BusinessException(ErrorCode.INVALID_INPUT);
    }
    return cleaned.toUpperCase(Locale.ROOT);
  }
}
