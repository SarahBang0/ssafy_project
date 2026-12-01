package com.ssafy.bidalarm.global.auth;

import java.time.Instant;

/** 발급한 토큰과 만료 시각. */
public record IssuedToken(String token, Instant expiresAt) {}
