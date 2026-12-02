package com.ssafy.bidalarm.member.controller;

import com.ssafy.bidalarm.global.auth.IssuedToken;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/** Refresh 쿠키 만들기·지우기. D-63 */
@Component
public class RefreshCookies {

  public static final String NAME = "refresh_token";
  public static final String PATH = "/api/auth";

  public void add(HttpServletResponse response, IssuedToken refresh) {
    write(response, refresh.token(), Duration.ofDays(14));
  }

  public void clear(HttpServletResponse response) {
    write(response, "", Duration.ZERO);
  }

  private void write(HttpServletResponse response, String value, Duration maxAge) {
    ResponseCookie cookie =
        ResponseCookie.from(NAME, value).httpOnly(true).path(PATH).maxAge(maxAge).build();
    response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
  }
}
