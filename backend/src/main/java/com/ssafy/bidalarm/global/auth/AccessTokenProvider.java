package com.ssafy.bidalarm.global.auth;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import javax.crypto.SecretKey;

/** Access JWT 발급·검사. */
public class AccessTokenProvider {

  private static final int MIN_SECRET_BYTES = 32;
  private static final Duration TTL = Duration.ofMinutes(30);

  private final SecretKey key;
  private final Clock clock;

  public AccessTokenProvider(String secret, Clock clock) {
    byte[] secretBytes = secret == null ? null : secret.getBytes(StandardCharsets.UTF_8);
    if (secretBytes == null || secretBytes.length < MIN_SECRET_BYTES) {
      throw new JwtConfigException("JWT 서명 키(JWT_SECRET)가 없거나 32바이트보다 짧습니다.");
    }
    this.key = Keys.hmacShaKeyFor(secretBytes);
    this.clock = clock;
  }

  public IssuedToken issue(long memberId, long companyId, String role) {
    Instant now = clock.instant();
    Instant expiresAt = now.plus(TTL);
    String token =
        Jwts.builder()
            .claim("memberId", memberId)
            .claim("companyId", companyId)
            .claim("role", role)
            .issuedAt(Date.from(now))
            .expiration(Date.from(expiresAt))
            .signWith(key, Jwts.SIG.HS256)
            .compact();
    return new IssuedToken(token, expiresAt);
  }

  public Optional<AuthMember> parse(String token) {
    if (token == null || token.isBlank()) {
      return Optional.empty();
    }
    try {
      Claims claims =
          Jwts.parser()
              .verifyWith(key)
              .clock(() -> Date.from(clock.instant()))
              .build()
              .parseSignedClaims(token)
              .getPayload();
      Date exp = claims.getExpiration();
      // jjwt는 「지금 > exp」만 무효로 보므로 「지금 >= exp」도 무효가 되게 직접 검사한다.
      if (exp == null || !clock.instant().isBefore(exp.toInstant())) {
        return Optional.empty();
      }
      Number memberId = claims.get("memberId", Number.class);
      Number companyId = claims.get("companyId", Number.class);
      String role = claims.get("role", String.class);
      if (memberId == null || companyId == null || role == null) {
        return Optional.empty();
      }
      return Optional.of(new AuthMember(memberId.longValue(), companyId.longValue(), role));
    } catch (RuntimeException e) {
      return Optional.empty();
    }
  }
}
