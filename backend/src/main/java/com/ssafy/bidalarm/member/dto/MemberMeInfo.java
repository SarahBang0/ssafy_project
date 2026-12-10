package com.ssafy.bidalarm.member.dto;

/** 내 정보 조회(GET /api/members/me) 응답. MemberInfo + 비밀번호 유무. FR-USER-10.5 */
public record MemberMeInfo(
    long id,
    String name,
    String email,
    String role,
    long companyId,
    String companyName,
    boolean admin,
    boolean hasPassword,
    String memberType) {}
