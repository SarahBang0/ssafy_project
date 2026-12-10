package com.ssafy.bidalarm.member.service;

import com.ssafy.bidalarm.member.dto.NaverSignupRequest;
import org.springframework.stereotype.Service;

/** 네이버로 처음 온 사람의 가입. FR-USER-10.13 (Red 껍데기) */
@Service
public class NaverSignupService {

  public LoginResult signup(NaverSignupRequest request) {
    throw new UnsupportedOperationException("FR-USER-10.13 미구현");
  }
}
