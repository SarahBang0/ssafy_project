package com.ssafy.bidalarm.global.auth;

/** Access 토큰에서 꺼낸 로그인 회원 정보. */
public record AuthMember(long memberId, long companyId, String role) {}
