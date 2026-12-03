package com.ssafy.bidalarm.member.dto;

/** 비밀번호 재설정 요청. FR-USER-08.3 */
public record PasswordResetRequest(String email) {}
