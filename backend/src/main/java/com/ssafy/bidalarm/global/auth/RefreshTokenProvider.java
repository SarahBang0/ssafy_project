package com.ssafy.bidalarm.global.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

/** Refresh 토큰 발급·해시. */
public class RefreshTokenProvider {

  private static final int TOKEN_BYTES = 32;
  private static final Duration TTL = Duration.ofDays(14);

  private final Clock clock;
  private final SecureRandom random = new SecureRandom();

  public RefreshTokenProvider(Clock clock) {
    this.clock = clock;
  }

  public IssuedToken issue() {
    byte[] bytes = new byte[TOKEN_BYTES];
    random.nextBytes(bytes);
    String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    Instant expiresAt = clock.instant().plus(TTL);
    return new IssuedToken(token, expiresAt);
  }

  public String hash(String token) {
    try {
      byte[] digest =
          MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
      return HexFormat.of().formatHex(digest);
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }
}
