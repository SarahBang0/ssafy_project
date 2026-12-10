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
    String provider) {}
