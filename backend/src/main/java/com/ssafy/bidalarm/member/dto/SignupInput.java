package com.ssafy.bidalarm.member.dto;

/** 검증·정규화를 마친 가입 입력. FR-USER-01.1 */
public record SignupInput(String email, String password, String name, String companyName) {}
