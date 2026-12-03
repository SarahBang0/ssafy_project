package com.ssafy.bidalarm.member.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.member.service.MemberInputValidator;
import java.time.Clock;
import org.springframework.web.client.RestClient;

/** 구글 코드를 ID 토큰으로 바꾸고 검사한다. FR-USER-10.1 (빈 껍데기) */
public class GoogleClient {

  public GoogleClient(
      RestClient.Builder builder,
      GoogleClientProperties properties,
      MemberInputValidator validator,
      ObjectMapper objectMapper,
      Clock clock) {}

  public GoogleAccount verify(String code, String nonce) {
    throw new UnsupportedOperationException("FR-USER-10.1 미구현");
  }
}
