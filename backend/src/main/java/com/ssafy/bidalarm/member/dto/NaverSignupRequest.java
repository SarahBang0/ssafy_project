package com.ssafy.bidalarm.member.dto;

public record NaverSignupRequest(
    String ticket, String name, String companyName, String memberType, String inviteCode) {

  public NaverSignupRequest(String ticket, String name, String companyName) {
    this(ticket, name, companyName, null, null);
  }
}
