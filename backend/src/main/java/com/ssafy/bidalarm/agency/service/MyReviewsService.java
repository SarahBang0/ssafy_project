package com.ssafy.bidalarm.agency.service;

import com.ssafy.bidalarm.agency.dto.ReviewListResponse;
import com.ssafy.bidalarm.global.auth.AuthMember;
import org.springframework.stereotype.Service;

/** 내가 쓴 기관 리뷰 목록. FR-MYPAGE-02.3 (빈 껍데기) */
@Service
public class MyReviewsService {

  public ReviewListResponse list(AuthMember member, Integer page, Integer size) {
    throw new UnsupportedOperationException("FR-MYPAGE-02.3 미구현");
  }
}
