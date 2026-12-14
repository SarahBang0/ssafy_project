package com.ssafy.bidalarm.member.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import com.ssafy.bidalarm.global.auth.RefreshTokenProvider;
import jakarta.servlet.http.Cookie;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

/** FR-USER-05.4 비밀번호 변경 뒤 로그인 정리. H2 + 고정 시계(KST 2026-12-01 10:00). */
@SpringBootTest
@AutoConfigureMockMvc
class MemberPasswordRefreshTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String PASSWORD = "abcd1234";
  private static final String NEW_PASSWORD = "newpass99";
  private static final String RAW_A = "raw-refresh-device-a";
  private static final String RAW_B = "raw-refresh-device-b";
  private static final String RAW_LEE = "raw-refresh-lee";
  private static final String RAW_GONE = "raw-refresh-gone";
  private static final LocalDateTime FUTURE = LocalDateTime.of(2026, 12, 10, 10, 0, 0);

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
  @Autowired PasswordEncoder passwordEncoder;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    insertMember(1, "kim@a.com", "김철수", "ACTIVE");
    insertMember(2, "lee@a.com", "이영희", "ACTIVE");
    insertMember(3, "gone@a.com", "탈퇴자", "INACTIVE");
    insertRefresh(1, RAW_A);
    insertRefresh(1, RAW_B);
    insertRefresh(2, RAW_LEE);
    insertRefresh(3, RAW_GONE);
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

  private void insertMember(long id, String email, String name, String status) {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (?, 10, ?, ?, ?, 'OWNER', ?)",
        id,
        email,
        passwordEncoder.encode(PASSWORD),
        name,
        status);
  }

  private void insertRefresh(long memberId, String raw) {
    jdbc.update(
        "INSERT INTO refresh_token (member_id, token_hash, expires_at) VALUES (?, ?, ?)",
        memberId,
        refreshTokenProvider.hash(raw),
        FUTURE);
  }

  private String access(long memberId) {
    return accessTokenProvider.issue(memberId, 10, "OWNER").token();
  }

  private List<Map<String, Object>> rows(long memberId) {
    return jdbc.queryForList(
        "SELECT token_hash, expires_at FROM refresh_token WHERE member_id = ?", memberId);
  }

  private MvcResult patchPassword(String accessToken, String current, String next)
      throws Exception {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("currentPassword", current);
    body.put("newPassword", next);
    return mockMvc
        .perform(
            patch("/api/members/me/password")
                .header("Authorization", "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)))
        .andReturn();
  }

  private ResultActions refresh(String raw) throws Exception {
    return mockMvc.perform(post("/api/auth/refresh").cookie(new Cookie("refresh_token", raw)));
  }

  private String newCookieValue(MvcResult r) {
    Cookie cookie = r.getResponse().getCookie("refresh_token");
    assertThat(cookie).as("새 refresh_token 쿠키").isNotNull();
    return cookie.getValue();
  }

  // 1
  @Test
  void 비밀번호를_바꾸면_새_Refresh_쿠키를_내리고_김철수_행_하나만_남는다() throws Exception {
    // Given 김철수의 Access, 김철수 행 2개, 이영희 행 1개

    // When
    MvcResult result = patchPassword(access(1), PASSWORD, NEW_PASSWORD);

    // Then
    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    assertThat(result.getResponse().getHeader("Set-Cookie"))
        .contains("refresh_token=")
        .contains("HttpOnly")
        .contains("Path=/api/auth")
        .contains("Max-Age=7200");
    String cookieValue = newCookieValue(result);
    List<Map<String, Object>> kim = rows(1);
    assertThat(kim).hasSize(1);
    assertThat(kim.get(0).get("token_hash")).isEqualTo(refreshTokenProvider.hash(cookieValue));
    assertThat(((Timestamp) kim.get(0).get("expires_at")).toLocalDateTime())
        .isEqualTo(LocalDateTime.of(2026, 12, 1, 12, 0, 0));
    List<Map<String, Object>> lee = rows(2);
    assertThat(lee).hasSize(1);
    assertThat(lee.get(0).get("token_hash")).isEqualTo(refreshTokenProvider.hash(RAW_LEE));
  }

  // 8 (FR-USER-02.13)
  @Test
  void 비밀번호를_바꾸면_새_행의_created_at은_시계_시각이다() throws Exception {
    // Given 김철수 행 2개 (DB 기본값이 아닌 앱 시계가 기준)

    // When
    MvcResult result = patchPassword(access(1), PASSWORD, NEW_PASSWORD);

    // Then
    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    assertThat(
            jdbc.queryForObject(
                    "SELECT created_at FROM refresh_token WHERE member_id = 1", Timestamp.class)
                .toLocalDateTime())
        .isEqualTo(LocalDateTime.of(2026, 12, 1, 10, 0, 0));
  }

  // 2
  @Test
  void 비밀번호를_바꾸면_다른_기기의_옛_Refresh는_401이고_새_쿠키는_재발급된다() throws Exception {
    // Given 기기 A·B의 옛 쿠키가 있고 비밀번호를 바꿨다
    MvcResult changed = patchPassword(access(1), PASSWORD, NEW_PASSWORD);
    assertThat(changed.getResponse().getStatus()).isEqualTo(200);
    String fresh = newCookieValue(changed);

    // When / Then
    refresh(RAW_A).andExpect(status().isUnauthorized());
    refresh(RAW_B).andExpect(status().isUnauthorized());
    refresh(fresh).andExpect(status().isOk());
  }

  // 3
  @Test
  void 김철수_Refresh_행이_없어도_비밀번호를_바꾸면_쿠키를_내리고_행_하나가_생긴다() throws Exception {
    // Given 김철수 행 0개
    jdbc.update("DELETE FROM refresh_token WHERE member_id = 1");

    // When
    MvcResult result = patchPassword(access(1), PASSWORD, NEW_PASSWORD);

    // Then
    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    assertThat(result.getResponse().getHeader("Set-Cookie")).isNotNull();
    assertThat(rows(1)).hasSize(1);
  }

  // 4 (회귀 보호)
  @Test
  void 현재_비밀번호가_틀려_400이면_행은_그대로이고_쿠키를_내리지_않는다() throws Exception {
    // Given 김철수 행 2개

    // When
    MvcResult result = patchPassword(access(1), "wrong999", NEW_PASSWORD);

    // Then
    assertThat(result.getResponse().getStatus()).isEqualTo(400);
    assertThat(result.getResponse().getHeader("Set-Cookie")).isNull();
    assertThat(rows(1)).hasSize(2);
  }

  // 5 (회귀 보호)
  @Test
  void 탈퇴한_회원은_맞는_입력이어도_401이고_행은_그대로이며_쿠키를_내리지_않는다() throws Exception {
    // Given 탈퇴자의 Access, 그의 행 1개

    // When
    MvcResult result = patchPassword(access(3), PASSWORD, NEW_PASSWORD);

    // Then
    assertThat(result.getResponse().getStatus()).isEqualTo(401);
    assertThat(result.getResponse().getHeader("Set-Cookie")).isNull();
    assertThat(rows(3)).hasSize(1);
  }
}
