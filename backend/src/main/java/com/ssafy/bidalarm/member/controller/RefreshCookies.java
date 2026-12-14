package com.ssafy.bidalarm.member.controller;

import com.ssafy.bidalarm.global.auth.IssuedToken;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Clock;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/** Refresh 쿠키 만들기·지우기. D-63 */
@Component
public class RefreshCookies {

  public static final String NAME = "refresh_token";
  public static final String PATH = "/api/auth";

  private final boolean secure;
  private final Clock clock;

  public RefreshCookies(@Value("${auth.cookie.secure:false}") boolean secure, Clock clock) {
    this.secure = secure;
    this.clock = clock;
  }

  public void add(HttpServletResponse response, IssuedToken refresh) {
    write(response, refresh.token(), Duration.ofSeconds(remainingSeconds(refresh)));
  }

  /** 남은 시간을 초 단위로 올림한다. 최소 1초. */
  private long remainingSeconds(IssuedToken refresh) {
    long remainingMillis = Duration.between(clock.instant(), refresh.expiresAt()).toMillis();
    long roundedUpSeconds = (long) Math.ceil(remainingMillis / 1000.0);
    return Math.max(1, roundedUpSeconds);
  }

  public void clear(HttpServletResponse response) {
    write(response, "", Duration.ZERO);
  }

  private void write(HttpServletResponse response, String value, Duration maxAge) {
    ResponseCookie cookie =
        ResponseCookie.from(NAME, value)
            .httpOnly(true)
            .secure(secure)
            .sameSite("Lax")
            .path(PATH)
            .maxAge(maxAge)
            .build();
    response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
  }
}
