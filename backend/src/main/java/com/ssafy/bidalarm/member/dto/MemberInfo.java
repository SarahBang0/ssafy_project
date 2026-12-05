package com.ssafy.bidalarm.member.dto;

/** 로그인·내 정보 응답의 회원 정보. FR-USER-02.2 · 05.1 · FR-ADMIN-01.1 */
public record MemberInfo(
    long id,
    String name,
    String email,
    String role,
    long companyId,
    String companyName,
    boolean admin) {}
