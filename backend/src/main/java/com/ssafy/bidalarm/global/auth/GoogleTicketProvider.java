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

/** 구글 확인표(JWT) 발급·검사. FR-USER-10.2 */
public class GoogleTicketProvider {

  /** 확인표의 용도. */
  public enum Purpose {
    SIGNUP("signup"),
    LINK("link");

    private final String value;

    Purpose(String value) {
      this.value = value;
    }
  }

  private static final int MIN_SECRET_BYTES = 32;
  private static final Duration TTL = Duration.ofMinutes(10);

  private final SecretKey key;
  private final Clock clock;

  public GoogleTicketProvider(String secret, Clock clock) {
    byte[] secretBytes = secret == null ? null : secret.getBytes(StandardCharsets.UTF_8);
    if (secretBytes == null || secretBytes.length < MIN_SECRET_BYTES) {
      throw new JwtConfigException("JWT 서명 키(JWT_SECRET)가 없거나 32바이트보다 짧습니다.");
    }
    this.key = Keys.hmacShaKeyFor(secretBytes);
    this.clock = clock;
  }

  public String issue(Purpose purpose, String sub, String email) {
    Instant now = clock.instant();
    return Jwts.builder()
        .claim("purpose", purpose.value)
        .claim("provider", "GOOGLE")
        .subject(sub)
        .claim("email", email)
        .issuedAt(Date.from(now))
        .expiration(Date.from(now.plus(TTL)))
        .signWith(key, Jwts.SIG.HS256)
        .compact();
  }

  public Optional<GoogleTicket> parse(String ticket, Purpose purpose) {
    if (ticket == null || ticket.isBlank()) {
      return Optional.empty();
    }
    try {
      Claims claims =
          Jwts.parser()
              .verifyWith(key)
              .clock(() -> Date.from(clock.instant()))
              .build()
              .parseSignedClaims(ticket)
              .getPayload();
      Date exp = claims.getExpiration();
      // jjwt는 「지금 > exp」만 무효로 보므로 「지금 >= exp」도 무효가 되게 직접 검사한다.
      if (exp == null || !clock.instant().isBefore(exp.toInstant())) {
        return Optional.empty();
      }
      String ticketPurpose = claims.get("purpose", String.class);
      String sub = claims.getSubject();
      String email = claims.get("email", String.class);
      Object provider = claims.get("provider");
      if (provider != null && !"GOOGLE".equals(provider)) {
        return Optional.empty();
      }
      if (!purpose.value.equals(ticketPurpose) || sub == null || email == null) {
        return Optional.empty();
      }
      return Optional.of(new GoogleTicket(sub, email));
    } catch (RuntimeException e) {
      return Optional.empty();
    }
  }
}
