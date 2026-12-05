package com.ssafy.bidalarm.agency.service;

import com.ssafy.bidalarm.agency.dto.AgencyReviewItem;
import com.ssafy.bidalarm.agency.dto.AgencyReviewRequest;
import com.ssafy.bidalarm.global.auth.AuthMember;
import org.springframework.stereotype.Service;

/** 기관 리뷰 쓰기. FR-REVIEW-02.1 */
@Service
public class AgencyReviewService {

  public AgencyReviewItem create(
      AuthMember writer, String agencyCode, AgencyReviewRequest request) {
    throw new UnsupportedOperationException("FR-REVIEW-02.1 미구현");
  }
}
