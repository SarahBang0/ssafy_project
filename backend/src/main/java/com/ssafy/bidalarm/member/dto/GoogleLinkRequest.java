package com.ssafy.bidalarm.member.dto;

/** 이미 가입한 회원에 구글 잇기 요청. FR-USER-10.4 */
public record GoogleLinkRequest(String ticket, String password) {}
