package com.ssafy.bidalarm.member.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.auth.RefreshTokenProvider;
import jakarta.servlet.http.Cookie;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** FR-USER-02.4 재발급 API. H2 + 고정 시계(KST 2026-12-01 10:00). */
@SpringBootTest
@AutoConfigureMockMvc
class AuthRefreshTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String RAW = "raw-refresh-token-for-test";
  private static final LocalDateTime VALID_EXPIRES = LocalDateTime.of(2026, 12, 15, 10, 0, 0);

  @TestConfiguration
  static class TestBeans {
    @Bean
    @Primary
    Clock fixedClock() {
      return Clock.fixed(Instant.parse("2026-12-01T01:00:00Z"), KST);
    }
  }

  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired JdbcTemplate jdbc;
  @Autowired AccessTokenProvider accessTokenProvider;
  @Autowired RefreshTokenProvider refreshTokenProvider;

  @Value("${auth.jwt.secret}")
  String secret;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    insertMember(1, "name@company.com", "ACTIVE");
    insertMember(2, "gone@company.com", "INACTIVE");
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM refresh_token");
    jdbc.update("DELETE FROM member");
    jdbc.update("DELETE FROM company");
  }

  private void insertMember(long id, String email, String status) {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (?, 10, ?, 'unused-hash', '홍길동', 'OWNER', ?)",
        id,
        email,
        status);
  }

  private void insertRefresh(long memberId, String raw, LocalDateTime expiresAt) {
    jdbc.update(
        "INSERT INTO refresh_token (member_id, token_hash, expires_at) VALUES (?, ?, ?)",
        memberId,
        refreshTokenProvider.hash(raw),
        expiresAt);
  }

  private ResultActions refresh(Cookie cookie) throws Exception {
    return mockMvc.perform(post("/api/auth/refresh").cookie(cookie));
  }

  private ResultActions refresh(String raw) throws Exception {
    return refresh(new Cookie("refresh_token", raw));
  }

  private List<Map<String, Object>> refreshRows() {
    return jdbc.queryForList("SELECT id, member_id, token_hash, expires_at FROM refresh_token");
  }

  private void 응답은_401_UNAUTHORIZED(ResultActions r) throws Exception {
    r.andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
  }

  // 1
  @Test
  void 유효한_쿠키로_재발급하면_200이고_accessToken에_회원_회사_역할이_담긴다() throws Exception {
    // Given 유효 Refresh 행 (만료 12/15), ACTIVE 회원
    insertRefresh(1, RAW, VALID_EXPIRES);

    // When (Access 헤더 없이)
    String json =
        refresh(RAW).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

    // Then
    String accessToken = objectMapper.readTree(json).path("data").path("accessToken").asText();
    assertThat(accessTokenProvider.parse(accessToken)).contains(new AuthMember(1L, 10L, "OWNER"));
  }

  // 1
  @Test
  void 유효한_쿠키로_재발급하면_응답에_회원_정보가_담긴다() throws Exception {
    // Given
    insertRefresh(1, RAW, VALID_EXPIRES);

    // When
    ResultActions result = refresh(RAW);

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.member.id").value(1))
        .andExpect(jsonPath("$.data.member.name").value("홍길동"))
        .andExpect(jsonPath("$.data.member.email").value("name@company.com"))
        .andExpect(jsonPath("$.data.member.role").value("OWNER"))
        .andExpect(jsonPath("$.data.member.companyId").value(10))
        .andExpect(jsonPath("$.data.member.companyName").value("가나다건설"));
  }

  // 2
  @Test
  void 재발급해도_Set_Cookie가_없고_Refresh_행은_그대로다() throws Exception {
    // Given
    insertRefresh(1, RAW, VALID_EXPIRES);
    List<Map<String, Object>> before = refreshRows();

    // When
    ResultActions result = refresh(RAW);

    // Then
    result.andExpect(status().isOk()).andExpect(header().doesNotExist("Set-Cookie"));
    assertThat(refreshRows()).isEqualTo(before);
  }

  // 3
  @Test
  void 같은_쿠키로_두_번_재발급해도_둘_다_200이다() throws Exception {
    // Given
    insertRefresh(1, RAW, VALID_EXPIRES);

    // When / Then
    refresh(RAW).andExpect(status().isOk());
    refresh(RAW).andExpect(status().isOk());
  }

  // 4
  @Test
  void 만료된_Access가_Authorization에_있어도_쿠키가_유효하면_200이다() throws Exception {
    // Given 09:30 발급 → 10:00 정각 만료된 Access
    insertRefresh(1, RAW, VALID_EXPIRES);
    Clock at0930 = Clock.fixed(Instant.parse("2026-12-01T00:30:00Z"), KST);
    String expired = new AccessTokenProvider(secret, at0930).issue(1L, 10L, "OWNER").token();

    // When
    ResultActions result =
        mockMvc.perform(
            post("/api/auth/refresh")
                .cookie(new Cookie("refresh_token", RAW))
                .header("Authorization", "Bearer " + expired));

    // Then
    result.andExpect(status().isOk());
  }

  // 5
  @Test
  void 쿠키가_없으면_401_UNAUTHORIZED이다() throws Exception {
    // Given 유효 Refresh 행은 있지만 쿠키는 보내지 않음
    insertRefresh(1, RAW, VALID_EXPIRES);

    // When / Then
    응답은_401_UNAUTHORIZED(mockMvc.perform(post("/api/auth/refresh")));
  }

  // 6
  @Test
  void 쿠키_값이_빈_문자열이면_401이다() throws Exception {
    // Given
    insertRefresh(1, RAW, VALID_EXPIRES);

    // When / Then
    응답은_401_UNAUTHORIZED(refresh(""));
  }

  // 7
  @Test
  void DB에_없는_토큰이면_401이다() throws Exception {
    // Given 행은 다른 토큰의 것
    insertRefresh(1, RAW, VALID_EXPIRES);

    // When / Then
    응답은_401_UNAUTHORIZED(refresh("unknown-token"));
  }

  // 8
  @Test
  void 만료_시각이_지금_정각이면_401이다() throws Exception {
    // Given expires_at = 10:00:00 (= 지금)
    insertRefresh(1, RAW, LocalDateTime.of(2026, 12, 1, 10, 0, 0));

    // When / Then
    응답은_401_UNAUTHORIZED(refresh(RAW));
  }

  // 9
  @Test
  void 만료_시각이_지금보다_1초_뒤면_200이다() throws Exception {
    // Given expires_at = 10:00:01
    insertRefresh(1, RAW, LocalDateTime.of(2026, 12, 1, 10, 0, 1));

    // When / Then
    refresh(RAW).andExpect(status().isOk());
  }

  // 10
  @Test
  void INACTIVE_회원의_유효한_행이면_401이고_행은_남아_있다() throws Exception {
    // Given 회원 2는 INACTIVE
    insertRefresh(2, RAW, VALID_EXPIRES);

    // When
    ResultActions result = refresh(RAW);

    // Then
    응답은_401_UNAUTHORIZED(result);
    assertThat(refreshRows()).hasSize(1);
  }
}
