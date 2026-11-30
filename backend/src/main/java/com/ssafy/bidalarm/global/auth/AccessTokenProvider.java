package com.ssafy.bidalarm.global.auth;

import java.time.Clock;
import java.util.Optional;

/** Access JWT 발급·검사. */
public class AccessTokenProvider {

  public AccessTokenProvider(String secret, Clock clock) {}

  public IssuedToken issue(long memberId, long companyId, String role) {
    throw new UnsupportedOperationException();
  }

  public Optional<AuthMember> parse(String token) {
    throw new UnsupportedOperationException();
  }
}
