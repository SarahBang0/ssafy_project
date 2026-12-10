package com.ssafy.bidalarm.member.client;

/** 네이버가 확인해 준 계정. FR-USER-10.10 */
public record NaverAccount(String id, String email, String name) {}
