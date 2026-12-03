package com.ssafy.bidalarm.member.dto;

/** 구글 로그인 요청. FR-USER-10.2 */
public record GoogleLoginRequest(String code, String nonce) {}
