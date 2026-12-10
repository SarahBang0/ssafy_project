package com.ssafy.bidalarm.member.dto;

/** 네이버로 처음 온 사람의 가입 요청. FR-USER-10.13 */
public record NaverSignupRequest(String ticket, String name, String companyName) {}
