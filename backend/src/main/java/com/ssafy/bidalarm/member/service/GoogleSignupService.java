package com.ssafy.bidalarm.member.service;

import com.ssafy.bidalarm.member.dto.GoogleSignupRequest;
import org.springframework.stereotype.Service;

/** 구글로 처음 온 사람의 가입. FR-USER-10.3 (빈 껍데기) */
@Service
public class GoogleSignupService {

  public LoginResult signup(GoogleSignupRequest request) {
    throw new UnsupportedOperationException("FR-USER-10.3 미구현");
  }
}
