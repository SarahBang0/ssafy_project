package com.ssafy.bidalarm.member.dto;

/** 이메일 중복 확인 응답. FR-USER-01.2 */
public record EmailCheckResponse(boolean available) {}
