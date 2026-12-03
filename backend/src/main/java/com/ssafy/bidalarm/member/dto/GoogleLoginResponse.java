package com.ssafy.bidalarm.member.dto;

import java.time.LocalDate;

/** 구글 로그인 응답 data. status에 따라 쓰는 칸이 다르다. FR-USER-10.2 */
public record GoogleLoginResponse(
    String status,
    String accessToken,
    MemberInfo member,
    String ticket,
    String email,
    String name,
    LocalDate rejoinableOn) {}
