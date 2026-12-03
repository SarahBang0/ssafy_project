package com.ssafy.bidalarm.member.client;

import java.time.Duration;

/** 구글 Client 설정값. FR-USER-10.1 */
public record GoogleClientProperties(
    String clientId,
    String clientSecret,
    String redirectUri,
    Duration connectTimeout,
    Duration readTimeout) {}
