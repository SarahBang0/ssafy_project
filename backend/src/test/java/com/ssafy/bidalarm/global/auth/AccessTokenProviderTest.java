package com.ssafy.bidalarm.global.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Base64;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class AccessTokenProviderTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String KEY = "test-secret-key-0123456789abcdef"; // 32바이트 가짜 키
  private static final String OTHER_KEY = "other-secret-key-0123456789abcde"; // 32바이트 가짜 키

  // KST 2026-12-01 10:00:00 기준
  private static final String T1000 = "2026-12-01T01:00:00Z";
  private static final String T102959 = "2026-12-01T01:29:59Z";
  private static final String T1030 = "2026-12-01T01:30:00Z";
  private static final String T103001 = "2026-12-01T01:30:01Z";

  private static Clock at(String utc) {
    return Clock.fixed(Instant.parse(utc), KST);
  }

  private IssuedToken issueAt1000() {
    return new AccessTokenProvider(KEY, at(T1000)).issue(1L, 10L, "OWNER");
  }

  private static String b64(String s) {
    return Base64.getUrlEncoder()
        .withoutPadding()
        .encodeToString(s.getBytes(StandardCharsets.UTF_8));
  }

  private static String payloadJson(String token) {
    return new String(Base64.getUrlDecoder().decode(token.split("\\.")[1]), StandardCharsets.UTF_8);
  }

  @Test
  void 발급한_토큰을_같은_시각에_검사하면_회원정보와_만료시각이_나온다() {
    AccessTokenProvider provider = new AccessTokenProvider(KEY, at(T1000));

    IssuedToken issued = provider.issue(1L, 10L, "OWNER");

    assertThat(provider.parse(issued.token())).contains(new AuthMember(1L, 10L, "OWNER"));
    assertThat(issued.expiresAt()).isEqualTo(Instant.parse(T1030));
  }

  @Test
  void 만료_1초_전에는_토큰이_유효하다() {
    IssuedToken issued = issueAt1000();

    Optional<AuthMember> result = new AccessTokenProvider(KEY, at(T102959)).parse(issued.token());

    assertThat(result).contains(new AuthMember(1L, 10L, "OWNER"));
  }

  @Test
  void 만료_정각에는_토큰이_무효다() {
    IssuedToken issued = issueAt1000();

    assertThat(new AccessTokenProvider(KEY, at(T1030)).parse(issued.token())).isEmpty();
  }

  @Test
  void 만료_1초_뒤에는_토큰이_무효다() {
    IssuedToken issued = issueAt1000();

    assertThat(new AccessTokenProvider(KEY, at(T103001)).parse(issued.token())).isEmpty();
  }

  @Test
  void 다른_키로_서명한_토큰은_무효다() {
    String token = new AccessTokenProvider(OTHER_KEY, at(T1000)).issue(1L, 10L, "OWNER").token();

    assertThat(new AccessTokenProvider(KEY, at(T1000)).parse(token)).isEmpty();
  }

  @Test
  void 본문을_고친_토큰은_무효다() {
    String token = issueAt1000().token();
    String[] parts = token.split("\\.");
    String forgedPayload = b64(payloadJson(token).replace("OWNER", "ADMIN"));
    String forged = parts[0] + "." + forgedPayload + "." + parts[2];

    assertThat(new AccessTokenProvider(KEY, at(T1000)).parse(forged)).isEmpty();
  }

  @Test
  void 서명_없는_alg_none_토큰은_무효다() {
    String token = issueAt1000().token();
    String unsigned = b64("{\"alg\":\"none\"}") + "." + token.split("\\.")[1] + ".";

    assertThat(new AccessTokenProvider(KEY, at(T1000)).parse(unsigned)).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(strings = {"abc", "a.b.c"})
  void 형식이_틀린_문자열은_예외_없이_무효다(String token) {
    assertThat(new AccessTokenProvider(KEY, at(T1000)).parse(token)).isEmpty();
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {"   "})
  void 비어_있는_토큰은_예외_없이_무효다(String token) {
    assertThat(new AccessTokenProvider(KEY, at(T1000)).parse(token)).isEmpty();
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {"1234567890123456789012345678901"}) // 31바이트
  void 키가_없거나_32바이트_미만이면_생성에_실패하고_메시지에_키가_없다(String secret) {
    assertThatThrownBy(() -> new AccessTokenProvider(secret, at(T1000)))
        .isInstanceOf(JwtConfigException.class)
        .satisfies(
            e -> {
              if (secret != null && !secret.isEmpty()) {
                assertThat(e.getMessage()).doesNotContain(secret);
              }
            });
  }

  @Test
  void 키가_정확히_32바이트면_정상_생성되고_발급과_검사가_된다() {
    AccessTokenProvider provider = new AccessTokenProvider(KEY, at(T1000));

    assertThat(provider.parse(provider.issue(1L, 10L, "OWNER").token()))
        .contains(new AuthMember(1L, 10L, "OWNER"));
  }

  @Test
  void 한글_11자_33바이트_키는_바이트로_세어_정상_생성된다() {
    String koreanKey = "가나다라마바사아자차카"; // 11자, UTF-8 33바이트
    assertThat(koreanKey.length()).isEqualTo(11);
    AccessTokenProvider provider = new AccessTokenProvider(koreanKey, at(T1000));

    assertThat(provider.parse(provider.issue(1L, 10L, "OWNER").token()))
        .contains(new AuthMember(1L, 10L, "OWNER"));
  }
}
