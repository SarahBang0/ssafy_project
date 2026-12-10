package com.ssafy.bidalarm.follow.service;

import com.ssafy.bidalarm.follow.dto.AgencyFollowResult;
import com.ssafy.bidalarm.global.auth.AuthMember;
import org.springframework.stereotype.Service;

/** 기관 팔로우. FR-FOLLOW-03.2 (빈 껍데기) */
@Service
public class AgencyFollowService {

  public AgencyFollowResult follow(String agencyCode, AuthMember member) {
    throw new UnsupportedOperationException("FR-FOLLOW-03.2 미구현");
  }
}
