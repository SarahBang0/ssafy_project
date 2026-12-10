package com.ssafy.bidalarm.member.dto;

/** 가입 갈래 검사 결과. COMPANY_JOIN이면 companyName null, 나머지는 inviteCode null. FR-USER-07.3 */
public record SignupRoute(
    String email,
    String password,
    String name,
    SignupKind kind,
    String companyName,
    String inviteCode) {}
