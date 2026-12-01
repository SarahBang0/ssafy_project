package com.ssafy.bidalarm.member.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import com.ssafy.bidalarm.global.auth.RefreshTokenProvider;
import jakarta.servlet.http.Cookie;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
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

/** FR-USER-02.5 로그아웃 API. H2 + 고정 시계(KST 2026-12-01 10:00). */
@SpringBootTest
@AutoConfigureMockMvc
class AuthLogoutTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String RAW_A = "raw-refresh-token-A";
  private static final String RAW_B = "raw-refresh-token-B";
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
  @Autowired JdbcTemplate jdbc;
  @Autowired RefreshTokenProvider refreshTokenProvider;

  @Value("${auth.jwt.secret}")
  String secret;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (1, 10, 'name@company.com', 'unused-hash', '홍길동', 'OWNER', 'ACTIVE')");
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

  private void insertRefresh(String raw, LocalDateTime expiresAt) {
    jdbc.update(
        "INSERT INTO refresh_token (member_id, token_hash, expires_at) VALUES (1, ?, ?)",
        refreshTokenProvider.hash(raw),
        expiresAt);
  }

  private ResultActions logout(String raw) throws Exception {
    return mockMvc.perform(post("/api/auth/logout").cookie(new Cookie("refresh_token", raw)));
  }

  private ResultActions refresh(String raw) throws Exception {
    return mockMvc.perform(post("/api/auth/refresh").cookie(new Cookie("refresh_token", raw)));
  }

  private int rowCount() {
    return jdbc.queryForObject("SELECT COUNT(*) FROM refresh_token", Integer.class);
  }

  private int rowCountOf(String raw) {
    return jdbc.queryForObject(
        "SELECT COUNT(*) FROM refresh_token WHERE token_hash = ?",
        Integer.class,
        refreshTokenProvider.hash(raw));
  }

  private void 쿠키를_지우는_Set_Cookie(ResultActions r) {
    List<String> cookies = r.andReturn().getResponse().getHeaders("Set-Cookie");
    assertThat(cookies).hasSize(1);
    String c = cookies.get(0);
    assertThat(c).startsWith("refresh_token=;");
    assertThat(c).contains("Max-Age=0");
    assertThat(c).contains("Path=/api/auth");
    assertThat(c).contains("HttpOnly");
  }

  private void 응답은_200_data_null(ResultActions r) throws Exception {
    r.andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data").doesNotExist());
  }

  // 1
  @Test
  void 유효한_쿠키로_로그아웃하면_200_data_null이고_그_행이_삭제된다() throws Exception {
    // Given
    insertRefresh(RAW_A, VALID_EXPIRES);

    // When (Access 헤더 없이)
    ResultActions result = logout(RAW_A);

    // Then
    응답은_200_data_null(result);
    assertThat(rowCountOf(RAW_A)).isZero();
  }

  // 2
  @Test
  void 로그아웃하면_refresh_token_쿠키를_지우는_Set_Cookie가_내려온다() throws Exception {
    // Given
    insertRefresh(RAW_A, VALID_EXPIRES);

    // When
    ResultActions result = logout(RAW_A);

    // Then
    result.andExpect(status().isOk());
    쿠키를_지우는_Set_Cookie(result);
  }

  // 3
  @Test
  void 같은_회원의_다른_기기_행은_남고_그_쿠키로_재발급된다() throws Exception {
    // Given 같은 회원의 행 A, B
    insertRefresh(RAW_A, VALID_EXPIRES);
    insertRefresh(RAW_B, VALID_EXPIRES);

    // When
    logout(RAW_A).andExpect(status().isOk());

    // Then
    assertThat(rowCountOf(RAW_B)).isEqualTo(1);
    refresh(RAW_B).andExpect(status().isOk());
  }

  // 4
  @Test
  void 로그아웃한_쿠키로_재발급하면_401_UNAUTHORIZED이다() throws Exception {
    // Given
    insertRefresh(RAW_A, VALID_EXPIRES);
    logout(RAW_A);

    // When / Then
    refresh(RAW_A)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
  }

  // 5
  @Test
  void 쿠키가_없어도_200이고_쿠키를_지우며_행은_그대로다() throws Exception {
    // Given
    insertRefresh(RAW_A, VALID_EXPIRES);

    // When (쿠키 없이)
    ResultActions result = mockMvc.perform(post("/api/auth/logout"));

    // Then
    응답은_200_data_null(result);
    쿠키를_지우는_Set_Cookie(result);
    assertThat(rowCount()).isEqualTo(1);
  }

  // 6
  @Test
  void DB에_없는_토큰이어도_200이고_쿠키를_지우며_다른_행은_그대로다() throws Exception {
    // Given
    insertRefresh(RAW_A, VALID_EXPIRES);

    // When
    ResultActions result = logout("unknown-token");

    // Then
    응답은_200_data_null(result);
    쿠키를_지우는_Set_Cookie(result);
    assertThat(rowCount()).isEqualTo(1);
  }

  // 7
  @Test
  void 쿠키_값이_빈_문자열이어도_200이고_쿠키를_지운다() throws Exception {
    // Given
    insertRefresh(RAW_A, VALID_EXPIRES);

    // When
    ResultActions result = logout("");

    // Then
    응답은_200_data_null(result);
    쿠키를_지우는_Set_Cookie(result);
  }

  // 8
  @Test
  void 만료된_행의_쿠키로_로그아웃하면_200이고_그_행이_삭제된다() throws Exception {
    // Given expires_at 과거
    insertRefresh(RAW_A, LocalDateTime.of(2026, 11, 30, 10, 0, 0));

    // When
    ResultActions result = logout(RAW_A);

    // Then
    result.andExpect(status().isOk());
    assertThat(rowCountOf(RAW_A)).isZero();
  }

  // 9
  @Test
  void 만료된_Access가_Authorization에_있어도_쿠키가_유효하면_200이다() throws Exception {
    // Given 09:30 발급 → 10:00 정각 만료된 Access
    insertRefresh(RAW_A, VALID_EXPIRES);
    Clock at0930 = Clock.fixed(Instant.parse("2026-12-01T00:30:00Z"), KST);
    String expired = new AccessTokenProvider(secret, at0930).issue(1L, 10L, "OWNER").token();

    // When
    ResultActions result =
        mockMvc.perform(
            post("/api/auth/logout")
                .cookie(new Cookie("refresh_token", RAW_A))
                .header("Authorization", "Bearer " + expired));

    // Then
    result.andExpect(status().isOk());
  }
}
