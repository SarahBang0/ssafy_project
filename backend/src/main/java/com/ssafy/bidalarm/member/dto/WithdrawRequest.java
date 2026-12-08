package com.ssafy.bidalarm.member.dto;

/** 탈퇴 요청. FR-USER-05.5 */
public record WithdrawRequest(String password, String email) {}
