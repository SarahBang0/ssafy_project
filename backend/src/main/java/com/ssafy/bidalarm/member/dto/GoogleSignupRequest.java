package com.ssafy.bidalarm.member.dto;

/** 구글로 처음 온 사람의 가입 요청. FR-USER-10.3 · FR-USER-07.6 */
public record GoogleSignupRequest(
    String ticket, String name, String companyName, String memberType, String inviteCode) {}
