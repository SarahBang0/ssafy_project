package com.ssafy.bidalarm.global.auth;

import java.time.Clock;
import java.util.Optional;

/** 구글 확인표(JWT) 발급·검사. FR-USER-10.2 */
public class GoogleTicketProvider {

  /** 확인표의 용도. */
  public enum Purpose {
    SIGNUP,
    LINK
  }

  public GoogleTicketProvider(String secret, Clock clock) {}

  public String issue(Purpose purpose, String sub, String email) {
    throw new UnsupportedOperationException("FR-USER-10.2 미구현");
  }

  public Optional<GoogleTicket> parse(String ticket, Purpose purpose) {
    throw new UnsupportedOperationException("FR-USER-10.2 미구현");
  }
}
