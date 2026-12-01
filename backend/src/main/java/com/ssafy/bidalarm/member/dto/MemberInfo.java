package com.ssafy.bidalarm.member.dto;

/** 로그인 응답의 회원 정보. FR-USER-02.2 */
public record MemberInfo(
    long id, String name, String email, String role, long companyId, String companyName) {}
