package com.ssafy.bidalarm.member.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.LocalDate;

/** 구글 로그인 응답 data. status에 따라 쓰는 칸이 다르고, 안 쓰는 칸(null)은 키가 빠진다. FR-USER-10.2 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record GoogleLoginResponse(
    String status,
    String accessToken,
    MemberInfo member,
    String ticket,
    String email,
    String name,
    LocalDate rejoinableOn,
    String provider) {

  public static GoogleLoginResponse loggedIn(String accessToken, MemberInfo member) {
    return new GoogleLoginResponse("LOGGED_IN", accessToken, member, null, null, null, null, null);
  }

  public static GoogleLoginResponse signupRequired(String ticket, String email, String name) {
    return new GoogleLoginResponse("SIGNUP_REQUIRED", null, null, ticket, email, name, null, null);
  }

  public static GoogleLoginResponse passwordRequired(String ticket, String email) {
    return new GoogleLoginResponse(
        "PASSWORD_REQUIRED", null, null, ticket, email, null, null, null);
  }

  public static GoogleLoginResponse withdrawn(LocalDate rejoinableOn) {
    return new GoogleLoginResponse("WITHDRAWN", null, null, null, null, null, rejoinableOn, null);
  }

  public static GoogleLoginResponse otherProvider(String provider) {
    return new GoogleLoginResponse("OTHER_PROVIDER", null, null, null, null, null, null, provider);
  }
}
