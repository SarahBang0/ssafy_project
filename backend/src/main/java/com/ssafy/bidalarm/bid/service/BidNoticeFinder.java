package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.mapper.BidNoticeMapper;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import java.util.Locale;
import org.springframework.stereotype.Service;

/** 공고 상세 조회 (입력 정리·404). FR-BID-03.1 */
@Service
public class BidNoticeFinder {

  private static final int MAX_BID_NO_LENGTH = 20;

  private final BidNoticeMapper mapper;

  public BidNoticeFinder(BidNoticeMapper mapper) {
    this.mapper = mapper;
  }

  public BidNotice find(String bidNo) {
    if (bidNo == null) {
      throw new BusinessException(ErrorCode.INVALID_INPUT);
    }
    String cleaned = bidNo.strip();
    if (cleaned.isEmpty() || cleaned.length() > MAX_BID_NO_LENGTH) {
      throw new BusinessException(ErrorCode.INVALID_INPUT);
    }
    return mapper
        .findLatestByBidNo(cleaned.toUpperCase(Locale.ROOT))
        .orElseThrow(() -> new BusinessException(ErrorCode.BID_NOT_FOUND));
  }
}
