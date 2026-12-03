package com.ssafy.bidalarm.member.client;

/** 구글이 확인해 준 계정. FR-USER-10.1 */
public record GoogleAccount(String sub, String email, String name) {}
