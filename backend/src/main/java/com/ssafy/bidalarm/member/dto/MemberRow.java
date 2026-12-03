package com.ssafy.bidalarm.member.dto;

/** 로그인용 회원 조회 행 (회사명 포함). FR-USER-02.2 */
public record MemberRow(
    long id,
    long companyId,
    String email,
    String passwordHash,
    String name,
    String role,
    String status,
    String companyName,
    boolean admin) {}
