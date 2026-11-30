package com.ssafy.bidalarm.global.auth;

import java.time.Clock;

/** Refresh 토큰 발급·해시. */
public class RefreshTokenProvider {

  public RefreshTokenProvider(Clock clock) {}

  public IssuedToken issue() {
    throw new UnsupportedOperationException();
  }

  public String hash(String token) {
    throw new UnsupportedOperationException();
  }
}
