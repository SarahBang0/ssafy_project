package com.ssafy.bidalarm.member.client;

import java.time.Duration;

/** 네이버 Client 설정값. FR-USER-10.10 */
public record NaverClientProperties(
    String clientId, String clientSecret, Duration connectTimeout, Duration readTimeout) {}
