package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.dto.BidQualificationResponse;
import org.springframework.stereotype.Service;

/** 공고 참가 자격 판정 서비스. FR-BID-06.4 */
@Service
public class BidQualificationService {

  public BidQualificationResponse getQualification(long memberId, String bidNo) {
    throw new UnsupportedOperationException("FR-BID-06.4 미구현");
  }
}
