package com.ssafy.bidalarm.member.dto;

/** 로그인 요청. FR-USER-02.2 */
public record LoginRequest(String email, String password) {}
