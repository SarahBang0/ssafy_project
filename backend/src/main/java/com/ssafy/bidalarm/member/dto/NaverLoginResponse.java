package com.ssafy.bidalarm.member.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.LocalDate;

/** 네이버 로그인 응답 data. 안 쓰는 칸(null)은 키가 빠진다. FR-USER-10.12 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record NaverLoginResponse(
    String status,
    String accessToken,
    MemberInfo member,
    String ticket,
    String email,
    String name,
    LocalDate rejoinableOn,
    String provider) {
  public static NaverLoginResponse loggedIn(String accessToken, MemberInfo member) {
    return new NaverLoginResponse("LOGGED_IN", accessToken, member, null, null, null, null, null);
  }

  public static NaverLoginResponse signupRequired(String ticket, String email, String name) {
    return new NaverLoginResponse("SIGNUP_REQUIRED", null, null, ticket, email, name, null, null);
  }

  public static NaverLoginResponse passwordRequired(String ticket, String email) {
    return new NaverLoginResponse("PASSWORD_REQUIRED", null, null, ticket, email, null, null, null);
  }

  public static NaverLoginResponse withdrawn(LocalDate rejoinableOn) {
    return new NaverLoginResponse("WITHDRAWN", null, null, null, null, null, rejoinableOn, null);
  }

  public static NaverLoginResponse otherProvider(String provider) {
    return new NaverLoginResponse("OTHER_PROVIDER", null, null, null, null, null, null, provider);
  }
}
