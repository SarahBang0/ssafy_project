package com.ssafy.bidalarm.global.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.global.auth.NaverTicketProvider.Purpose;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Date;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

/** FR-USER-10.12 케이스 11: 네이버 확인표. 시계 2026-12-03 12:00:00 KST에 만든다. */
class NaverTicketProviderTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String KEY = "test-only-fake-jwt-secret-key-not-for-production-0123456789";
  private static final Instant T1200 = Instant.parse("2026-12-03T03:00:00Z");
  private static final Instant T120959 = Instant.parse("2026-12-03T03:09:59Z");
  private static final Instant T1210 = Instant.parse("2026-12-03T03:10:00Z");
  private static final String ID = "naver-1";
  private static final String EMAIL = "a@naver.com";

  private static Clock at(Instant instant) {
    return Clock.fixed(instant, KST);
  }

  private static NaverTicketProvider providerAt(Instant instant) {
    return new NaverTicketProvider(KEY, at(instant));
  }

  /** 같은 키로 직접 만든 표. provider가 null이면 클레임을 넣지 않는다. */
  private static String rawTicket(String provider) {
    SecretKey key = Keys.hmacShaKeyFor(KEY.getBytes(StandardCharsets.UTF_8));
    var builder =
        Jwts.builder()
            .claim("purpose", "signup")
            .subject(ID)
            .claim("email", EMAIL)
            .issuedAt(Date.from(T1200))
            .expiration(Date.from(T1200.plusSeconds(600)));
    if (provider != null) {
      builder.claim("provider", provider);
    }
    return builder.signWith(key, Jwts.SIG.HS256).compact();
  }

  // 11
  @ParameterizedTest
  @EnumSource(Purpose.class)
  void 만든_지_9분_59초_뒤에는_용도_id_이메일이_그대로_나온다(Purpose purpose) {
    // Given
    String ticket = providerAt(T1200).issue(purpose, ID, EMAIL);

    // When
    var result = providerAt(T120959).parse(ticket, purpose);

    // Then
    assertThat(result).contains(new NaverTicket(ID, EMAIL));
  }

  // 11
  @ParameterizedTest
  @EnumSource(Purpose.class)
  void 만든_지_10분이_되면_무효다(Purpose purpose) {
    // Given
    String ticket = providerAt(T1200).issue(purpose, ID, EMAIL);

    // When
    var result = providerAt(T1210).parse(ticket, purpose);

    // Then
    assertThat(result).isEmpty();
  }

  // 11
  @Test
  void 네이버_확인표는_provider_클레임이_NAVER다() {
    // Given
    String ticket = providerAt(T1200).issue(Purpose.SIGNUP, ID, EMAIL);

    // When
    var claims =
        Jwts.parser()
            .verifyWith(Keys.hmacShaKeyFor(KEY.getBytes(StandardCharsets.UTF_8)))
            .clock(() -> Date.from(T1200))
            .build()
            .parseSignedClaims(ticket)
            .getPayload();

    // Then
    assertThat(claims.get("provider")).isEqualTo("NAVER");
  }

  // 11
  @Test
  void 구글_확인표는_네이버_파서에서_무효다() {
    // Given
    String ticket =
        new GoogleTicketProvider(KEY, at(T1200))
            .issue(GoogleTicketProvider.Purpose.SIGNUP, ID, EMAIL);

    // When
    var result = providerAt(T1200).parse(ticket, Purpose.SIGNUP);

    // Then
    assertThat(result).isEmpty();
  }

  // 11
  @ParameterizedTest
  @NullSource
  @ValueSource(strings = {"GOOGLE", "google", "KAKAO"})
  void provider가_NAVER가_아니거나_없는_확인표는_무효다(String provider) {
    // Given
    String ticket = rawTicket(provider);

    // When
    var result = providerAt(T1200).parse(ticket, Purpose.SIGNUP);

    // Then
    assertThat(result).isEmpty();
  }

  // 11 (대조: rawTicket 자체는 NAVER면 유효해야 위 무효가 provider 때문임이 드러난다)
  @Test
  void provider가_NAVER인_직접_만든_확인표는_유효하다() {
    // Given
    String ticket = rawTicket("NAVER");

    // When
    var result = providerAt(T1200).parse(ticket, Purpose.SIGNUP);

    // Then
    assertThat(result).contains(new NaverTicket(ID, EMAIL));
  }
}
