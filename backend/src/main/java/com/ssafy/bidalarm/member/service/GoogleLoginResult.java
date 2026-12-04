package com.ssafy.bidalarm.member.service;

import com.ssafy.bidalarm.global.auth.IssuedToken;
import com.ssafy.bidalarm.member.dto.GoogleLoginResponse;

/** 구글 로그인 결과: 응답 본문 + 쿠키로 내릴 Refresh(LOGGED_IN일 때만). FR-USER-10.2 */
public record GoogleLoginResult(GoogleLoginResponse response, IssuedToken refreshToken) {}
