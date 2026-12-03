package com.ssafy.bidalarm.member.dto;

/** 새 비밀번호 저장 요청. FR-USER-08.5 */
public record PasswordResetConfirmRequest(String token, String newPassword) {}
