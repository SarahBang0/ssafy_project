package com.ssafy.bidalarm.member.dto;

/** 네이버 로그인 요청. FR-USER-10.12 */
public record NaverLoginRequest(String code, String state) {}
