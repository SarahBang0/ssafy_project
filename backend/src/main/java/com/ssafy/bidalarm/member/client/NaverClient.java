package com.ssafy.bidalarm.member.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.member.service.MemberInputValidator;
import org.springframework.web.client.RestClient;

/** 네이버 코드를 토큰으로 바꾸고 회원 정보를 확인한다. FR-USER-10.10 (빈 껍데기) */
public class NaverClient {

  public NaverClient(
      RestClient.Builder builder,
      NaverClientProperties properties,
      MemberInputValidator validator,
      ObjectMapper objectMapper) {}

  public NaverAccount verify(String code, String state) {
    throw new UnsupportedOperationException();
  }
}
