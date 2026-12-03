package com.ssafy.bidalarm.global.auth;

/** 확인표에 담긴 구글 계정. FR-USER-10.2 */
public record GoogleTicket(String sub, String email) {}
