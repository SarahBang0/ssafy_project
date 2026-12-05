package com.ssafy.bidalarm.member.dto;

/** 비밀번호 변경 요청. FR-USER-05.3 */
public record PasswordChangeRequest(String currentPassword, String newPassword) {}
