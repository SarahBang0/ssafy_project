package com.ssafy.bidalarm.global.auth;

import java.time.Clock;
import java.util.Optional;

/** 네이버 확인표(JWT) 발급·검사. FR-USER-10.12 (Red 껍데기) */
public class NaverTicketProvider {

  /** 확인표의 용도. */
  public enum Purpose {
    SIGNUP,
    LINK
  }

  public NaverTicketProvider(String secret, Clock clock) {}

  public String issue(Purpose purpose, String id, String email) {
    throw new UnsupportedOperationException("FR-USER-10.12 미구현");
  }

  public Optional<NaverTicket> parse(String ticket, Purpose purpose) {
    throw new UnsupportedOperationException("FR-USER-10.12 미구현");
  }
}
