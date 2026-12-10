package com.ssafy.bidalarm.member.controller;

import static com.ssafy.bidalarm.member.controller.GoogleSignupFixtures.EMAIL;
import static com.ssafy.bidalarm.member.controller.GoogleSignupFixtures.SUB;
import static com.ssafy.bidalarm.member.controller.GoogleSignupFixtures.T1200;
import static com.ssafy.bidalarm.member.controller.GoogleSignupFixtures.counts;
import static com.ssafy.bidalarm.member.controller.GoogleSignupFixtures.signupRequest;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.member.client.GoogleAccount;
import com.ssafy.bidalarm.member.client.GoogleClient;
import com.ssafy.bidalarm.member.controller.GoogleSignupFixtures.MutableClock;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** FR-USER-10.11 구글 확인표의 provider 클레임 (케이스 6~8). */
@SpringBootTest
@AutoConfigureMockMvc
class GoogleTicketProviderClaimTest {

  private static final String PASSWORD = "Passw0rd!";
  private static final String CODE = "auth-code-secret-777";
  private static final String NONCE = "nonce-abc";

  @TestConfiguration
  static class TestBeans {
    @Bean
    @Primary
    MutableClock mutableClock() {
      return new MutableClock();
    }
  }

  @MockitoBean GoogleClient googleClient;

  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired JdbcTemplate jdbc;
  @Autowired MutableClock clock;
  @Autowired PasswordEncoder encoder;

  @Value("${auth.jwt.secret}")
  String secret;

  @BeforeEach
  void setUp() {
    GoogleSignupFixtures.clean(jdbc);
    clock.set(T1200);
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
  }

  @AfterEach
  void tearDown() {
    GoogleSignupFixtures.clean(jdbc);
  }

  /** 서버가 쓰는 것과 같은 비밀 키로 직접 만든 확인표. provider가 null이면 클레임을 넣지 않는다. */
  private String rawTicket(String purpose, String provider) {
    SecretKey key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    var builder =
        Jwts.builder()
            .claim("purpose", purpose)
            .subject(SUB)
            .claim("email", EMAIL)
            .issuedAt(Date.from(T1200))
            .expiration(Date.from(T1200.plusSeconds(600)));
    if (provider != null) {
      builder.claim("provider", provider);
    }
    return builder.signWith(key, Jwts.SIG.HS256).compact();
  }

  private ResultActions google() throws Exception {
    Map<String, Object> body = new HashMap<>();
    body.put("code", CODE);
    body.put("nonce", NONCE);
    return mockMvc.perform(
        post("/api/auth/google")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(body)));
  }

  private ResultActions signup(String ticket) throws Exception {
    return mockMvc.perform(signupRequest(objectMapper, ticket, "홍길동", "새건설"));
  }

  private ResultActions link(String ticket) throws Exception {
    Map<String, Object> body = new HashMap<>();
    body.put("ticket", ticket);
    body.put("password", PASSWORD);
    return mockMvc.perform(
        post("/api/auth/google/link")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(body)));
  }

  private void insertActiveMember() {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (1, 10, ?, ?, '홍길동', 'OWNER', 'ACTIVE')",
        EMAIL,
        encoder.encode(PASSWORD));
  }

  private String providerClaimOf(String ticket) throws Exception {
    String payload =
        new String(Base64.getUrlDecoder().decode(ticket.split("\\.")[1]), StandardCharsets.UTF_8);
    JsonNode claims = objectMapper.readTree(payload);
    return claims.has("provider") ? claims.get("provider").asText() : null;
  }

  // 6
  @Test
  void 구글_로그인이_낸_SIGNUP_REQUIRED_확인표에는_provider_GOOGLE이_들어_있다() throws Exception {
    // Given 처음 보는 구글 계정과 같은 이메일 회원 없음
    given(googleClient.verify(CODE, NONCE)).willReturn(new GoogleAccount(SUB, EMAIL, "구글이름"));

    // When
    ResultActions result = google();

    // Then
    JsonNode data =
        objectMapper.readTree(result.andReturn().getResponse().getContentAsString()).get("data");
    assertThat(data.get("status").asText()).isEqualTo("SIGNUP_REQUIRED");
    assertThat(providerClaimOf(data.get("ticket").asText())).isEqualTo("GOOGLE");
  }

  // 6
  @Test
  void 구글_로그인이_낸_PASSWORD_REQUIRED_확인표에는_provider_GOOGLE이_들어_있다() throws Exception {
    // Given 같은 이메일의 비밀번호 있는 회원
    insertActiveMember();
    given(googleClient.verify(CODE, NONCE)).willReturn(new GoogleAccount(SUB, EMAIL, "구글이름"));

    // When
    ResultActions result = google();

    // Then
    JsonNode data =
        objectMapper.readTree(result.andReturn().getResponse().getContentAsString()).get("data");
    assertThat(data.get("status").asText()).isEqualTo("PASSWORD_REQUIRED");
    assertThat(providerClaimOf(data.get("ticket").asText())).isEqualTo("GOOGLE");
  }

  // 7
  @Test
  void provider_클레임이_없는_signup_확인표로도_구글_가입이_된다() throws Exception {
    // Given
    String ticket = rawTicket("signup", null);

    // When
    ResultActions result = signup(ticket);

    // Then
    result.andExpect(status().isCreated());
  }

  // 7
  @Test
  void provider_클레임이_없는_link_확인표로도_구글_잇기가_된다() throws Exception {
    // Given
    insertActiveMember();
    String ticket = rawTicket("link", null);

    // When
    ResultActions result = link(ticket);

    // Then
    result.andExpect(status().isOk());
  }

  // 8
  @ParameterizedTest
  @ValueSource(strings = {"NAVER", "KAKAO", "", "google"})
  void provider_클레임이_GOOGLE이_아닌_signup_확인표로는_가입이_400이고_행이_안_생긴다(String provider) throws Exception {
    // Given
    String ticket = rawTicket("signup", provider);
    Map<String, Integer> before = counts(jdbc);

    // When
    ResultActions result = signup(ticket);

    // Then
    result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_GOOGLE_TICKET"));
    assertThat(counts(jdbc)).isEqualTo(before);
  }

  // 8
  @ParameterizedTest
  @ValueSource(strings = {"NAVER", "KAKAO", "", "google"})
  void provider_클레임이_GOOGLE이_아닌_link_확인표로는_잇기가_400이고_행이_안_생긴다(String provider) throws Exception {
    // Given
    insertActiveMember();
    String ticket = rawTicket("link", provider);
    Map<String, Integer> before = counts(jdbc);

    // When
    ResultActions result = link(ticket);

    // Then
    result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_GOOGLE_TICKET"));
    assertThat(counts(jdbc)).isEqualTo(before);
  }
}
