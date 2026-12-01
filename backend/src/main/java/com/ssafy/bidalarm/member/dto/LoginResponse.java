package com.ssafy.bidalarm.member.dto;

/** 로그인 응답 data. FR-USER-02.2 */
public record LoginResponse(String accessToken, MemberInfo member) {}
