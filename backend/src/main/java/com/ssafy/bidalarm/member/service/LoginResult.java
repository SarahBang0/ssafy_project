package com.ssafy.bidalarm.member.service;

import com.ssafy.bidalarm.global.auth.IssuedToken;
import com.ssafy.bidalarm.member.dto.LoginResponse;

/** 로그인 결과: 응답 본문 + 쿠키로 내릴 Refresh. FR-USER-02.2 */
public record LoginResult(LoginResponse response, IssuedToken refreshToken) {}
