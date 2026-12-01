package com.ssafy.bidalarm.global.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

class RefreshTokenProviderTest {

  private final RefreshTokenProvider provider =
      new RefreshTokenProvider(
          Clock.fixed(Instant.parse("2026-12-01T01:00:00Z"), ZoneId.of("Asia/Seoul")));

  @Test
  void 두_번_발급하면_서로_다른_토큰이다() {
    assertThat(provider.issue().token()).isNotEqualTo(provider.issue().token());
  }

  @Test
  void 발급한_토큰은_URL_안전_문자만_쓰고_43자_이상이다() {
    String token = provider.issue().token();

    assertThat(token).matches("^[A-Za-z0-9_-]+$");
    assertThat(token.length()).isGreaterThanOrEqualTo(43);
  }

  @Test
  void 발급한_토큰의_만료는_14일_뒤_같은_시각이다() {
    assertThat(provider.issue().expiresAt()).isEqualTo(Instant.parse("2026-12-15T01:00:00Z"));
  }

  @Test
  void abc의_해시는_SHA256_16진수_소문자_값이다() {
    String hash = provider.hash("abc");

    assertThat(hash).isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
    assertThat(hash).matches("^[0-9a-f]{64}$");
  }

  @Test
  void 같은_값의_해시는_같다() {
    assertThat(provider.hash("abc")).isEqualTo(provider.hash("abc"));
  }

  @Test
  void 다른_토큰의_해시는_다르다() {
    String a = provider.issue().token();
    String b = provider.issue().token();

    assertThat(provider.hash(a)).isNotEqualTo(provider.hash(b));
  }
}
