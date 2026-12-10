package com.ssafy.bidalarm.member.dto;

/** 이미 가입한 회원에 네이버 잇기 요청. FR-USER-10.14 */
public record NaverLinkRequest(String ticket, String password) {}
