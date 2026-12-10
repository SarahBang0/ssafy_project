package com.ssafy.bidalarm.member.dto;

/** 가입 요청. FR-USER-01.3 */
public record SignupRequest(
    String email,
    String password,
    String name,
    String companyName,
    String memberType,
    String inviteCode) {

  public SignupRequest(String email, String password, String name, String companyName) {
    this(email, password, name, companyName, null, null);
  }
}
