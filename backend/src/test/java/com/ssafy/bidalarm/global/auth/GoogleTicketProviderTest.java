package com.ssafy.bidalarm.global.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.global.auth.GoogleTicketProvider.Purpose;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** FR-USER-10.2 케이스 7: 확인표(JWT) 발급·검사. 시계 2026-12-03 12:00:00 KST에 만든다. */
class GoogleTicketProviderTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String KEY = "test-only-fake-jwt-secret-key-not-for-production-0123456789";
  private static final String OTHER_KEY = "another-test-only-secret-key-0123456789-abcdef";
  private static final Instant T1200 = Instant.parse("2026-12-03T03:00:00Z");
  private static final Instant T120959 = Instant.parse("2026-12-03T03:09:59Z");
  private static final Instant T1210 = Instant.parse("2026-12-03T03:10:00Z");
  private static final String SUB = "sub-1";
  private static final String EMAIL = "a@gmail.com";

  private static Clock at(Instant instant) {
    return Clock.fixed(instant, KST);
  }

  private static String issueAt1200(Purpose purpose) {
    return new GoogleTicketProvider(KEY, at(T1200)).issue(purpose, SUB, EMAIL);
  }

  private static GoogleTicketProvider providerAt(Instant instant) {
    return new GoogleTicketProvider(KEY, at(instant));
  }

  @ParameterizedTest
  @EnumSource(Purpose.class)
  void 만든_지_9분_59초_뒤에는_용도_sub_이메일이_그대로_나온다(Purpose purpose) {
    // Given 12:00:00에 만든 확인표
    String ticket = issueAt1200(purpose);

    // When
    var result = providerAt(T120959).parse(ticket, purpose);

    // Then
    assertThat(result).contains(new GoogleTicket(SUB, EMAIL));
  }

  @ParameterizedTest
  @EnumSource(Purpose.class)
  void 만든_지_10분이_되면_무효다(Purpose purpose) {
    // Given 12:00:00에 만든 확인표
    String ticket = issueAt1200(purpose);

    // When
    var result = providerAt(T1210).parse(ticket, purpose);

    // Then
    assertThat(result).isEmpty();
  }

  @Test
  void signup_용도로_만든_표를_link_용도로_검사하면_무효다() {
    // Given
    String ticket = issueAt1200(Purpose.SIGNUP);

    // When
    var result = providerAt(T1200).parse(ticket, Purpose.LINK);

    // Then
    assertThat(result).isEmpty();
  }

  @Test
  void link_용도로_만든_표를_signup_용도로_검사하면_무효다() {
    // Given
    String ticket = issueAt1200(Purpose.LINK);

    // When
    var result = providerAt(T1200).parse(ticket, Purpose.SIGNUP);

    // Then
    assertThat(result).isEmpty();
  }

  @Test
  void 내용_payload을_고친_표는_무효다() {
    // Given 이메일을 바꿔 다시 끼운 표 (서명은 그대로)
    String ticket = issueAt1200(Purpose.SIGNUP);
    String[] parts = ticket.split("\\.");
    String payload = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
    String forgedPayload = payload.replace(EMAIL, "evil@gmail.com");
    assertThat(forgedPayload).isNotEqualTo(payload);
    String forged =
        parts[0]
            + "."
            + Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(forgedPayload.getBytes(StandardCharsets.UTF_8))
            + "."
            + parts[2];

    // When
    var result = providerAt(T1200).parse(forged, Purpose.SIGNUP);

    // Then
    assertThat(result).isEmpty();
  }

  @Test
  void 서명을_고친_표는_무효다() {
    // Given 서명 첫 글자를 바꾼 표
    String ticket = issueAt1200(Purpose.SIGNUP);
    String[] parts = ticket.split("\\.");
    char first = parts[2].charAt(0);
    String forgedSignature = (first == 'A' ? 'B' : 'A') + parts[2].substring(1);
    String forged = parts[0] + "." + parts[1] + "." + forgedSignature;

    // When
    var result = providerAt(T1200).parse(forged, Purpose.SIGNUP);

    // Then
    assertThat(result).isEmpty();
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {"   "})
  void 비어_있는_표는_예외_없이_무효다(String ticket) {
    // Given null · "" · 공백뿐
    // When
    var result = providerAt(T1200).parse(ticket, Purpose.SIGNUP);

    // Then
    assertThat(result).isEmpty();
  }

  @Test
  void Access를_확인표_자리에_넣으면_무효다() {
    // Given 같은 키로 만든 Access
    String access = new AccessTokenProvider(KEY, at(T1200)).issue(1L, 10L, "OWNER").token();

    // When
    var result = providerAt(T1200).parse(access, Purpose.SIGNUP);

    // Then
    assertThat(result).isEmpty();
  }

  @ParameterizedTest
  @EnumSource(Purpose.class)
  void 확인표를_Access_자리에_넣으면_무효다(Purpose purpose) {
    // Given
    String ticket = issueAt1200(purpose);

    // When
    var result = new AccessTokenProvider(KEY, at(T1200)).parse(ticket);

    // Then
    assertThat(result).isEmpty();
  }

  @Test
  void 다른_비밀키로_만든_표는_무효다() {
    // Given
    String ticket =
        new GoogleTicketProvider(OTHER_KEY, at(T1200)).issue(Purpose.SIGNUP, SUB, EMAIL);

    // When
    var result = providerAt(T1200).parse(ticket, Purpose.SIGNUP);

    // Then
    assertThat(result).isEmpty();
  }
}
