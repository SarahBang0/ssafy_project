package com.ssafy.bidalarm.member.controller;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.global.auth.IssuedToken;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;

/** FR-USER-02.13 Refresh 쿠키 Max-Age = 행 만료 − 지금 (올림, 최소 1초). 고정 시계 KST 2026-12-14 10:00. */
class RefreshCookiesTest {

  private static final Instant NOW = Instant.parse("2026-12-14T01:00:00Z");
  private final RefreshCookies cookies =
      new RefreshCookies(false, Clock.fixed(NOW, ZoneId.of("Asia/Seoul")));

  // 3
  @Test
  void 만료가_3600초_뒤면_Max_Age는_3600이다() {
    // Given 만료 = 지금 + 3600초
    MockHttpServletResponse response = new MockHttpServletResponse();

    // When
    cookies.add(response, new IssuedToken("tok", NOW.plusSeconds(3600)));

    // Then
    assertThat(response.getHeader("Set-Cookie"))
        .contains("Max-Age=3600", "HttpOnly", "Path=/api/auth");
  }

  // 4
  @Test
  void 만료가_0점5초_뒤면_Max_Age는_올림해_1이다() {
    // Given 만료 = 지금 + 0.5초
    MockHttpServletResponse response = new MockHttpServletResponse();

    // When
    cookies.add(response, new IssuedToken("tok", NOW.plus(Duration.ofMillis(500))));

    // Then
    assertThat(response.getHeader("Set-Cookie")).contains("Max-Age=1;");
  }
}
