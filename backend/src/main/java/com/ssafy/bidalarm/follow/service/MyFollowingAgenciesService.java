package com.ssafy.bidalarm.follow.service;

import com.ssafy.bidalarm.follow.dto.MyFollowingAgenciesResponse;
import com.ssafy.bidalarm.global.auth.AuthMember;
import org.springframework.stereotype.Service;

/** 내가 팔로우한 기관 목록. FR-FOLLOW-03.5 */
@Service
public class MyFollowingAgenciesService {

  public MyFollowingAgenciesResponse list(Integer page, Integer size, AuthMember me) {
    throw new UnsupportedOperationException("FR-FOLLOW-03.5 미구현");
  }
}
