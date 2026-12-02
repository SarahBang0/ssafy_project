package com.ssafy.bidalarm.member.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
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
import org.springframework.test.web.servlet.ResultActions;

/** FR-USER-05.3 비밀번호 변경 API. H2 + 고정 시계(KST 2026-12-01 10:00). */
@SpringBootTest
@AutoConfigureMockMvc
class MemberPasswordChangeTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String PASSWORD = "abcd1234";
  private static final String NEW_PASSWORD = "newpass99";
  private static final String PASSWORD_MESSAGE = "비밀번호는 8~64자, 영문과 숫자를 포함해야 해요";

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
  @Autowired PasswordEncoder passwordEncoder;

  private String originalHash;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    insertMember(1, "kim@a.com", "김철수", "ACTIVE");
    insertMember(3, "gone@a.com", "탈퇴자", "INACTIVE");
    originalHash = dbHash(1);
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

  private String access(long memberId) {
    return accessTokenProvider.issue(memberId, 10, "OWNER").token();
  }

  private String dbHash(long id) {
    return jdbc.queryForObject("SELECT password_hash FROM member WHERE id = ?", String.class, id);
  }

  private String passwordJson(String current, String next) throws Exception {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("currentPassword", current);
    body.put("newPassword", next);
    return objectMapper.writeValueAsString(body);
  }

  private ResultActions patchPassword(String accessToken, String json) throws Exception {
    return mockMvc.perform(
        patch("/api/members/me/password")
            .header("Authorization", "Bearer " + accessToken)
            .contentType(MediaType.APPLICATION_JSON)
            .content(json));
  }

  private ResultActions login(String email, String password) throws Exception {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("email", email);
    body.put("password", password);
    return mockMvc.perform(
        post("/api/auth/login")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(body)));
  }

  private void 응답은_400(ResultActions r, String code, String message) throws Exception {
    r.andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value(code))
        .andExpect(jsonPath("$.error.message").value(message));
  }

  private void 응답은_401_UNAUTHORIZED(ResultActions r) throws Exception {
    r.andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
  }

  // 1
  @Test
  void 비밀번호를_바꾸면_200이고_해시가_바뀌며_새_비번으로만_로그인된다() throws Exception {
    // Given 김철수의 Access
    String token = access(1);

    // When
    ResultActions result = patchPassword(token, passwordJson(PASSWORD, NEW_PASSWORD));

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data").value((Object) null));
    assertThat(dbHash(1)).isNotEqualTo(originalHash).startsWith("$2");
    login("kim@a.com", NEW_PASSWORD).andExpect(status().isOk());
    login("kim@a.com", PASSWORD)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("INVALID_CREDENTIALS"));
  }

  // 2 (null, 7자, 65자, 숫자뿐, 영문뿐, 한글 포함)
  @ParameterizedTest
  @NullSource
  @ValueSource(
      strings = {
        "abc1234",
        "a1bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb",
        "12345678",
        "abcdefgh",
        "abcd1234한글"
      })
  void 새_비밀번호가_규칙에_어긋나면_400이고_해시는_그대로다(String newPassword) throws Exception {
    // Given 현재 비밀번호는 맞다
    String token = access(1);

    // When
    ResultActions result = patchPassword(token, passwordJson(PASSWORD, newPassword));

    // Then
    응답은_400(result, "INVALID_INPUT", PASSWORD_MESSAGE);
    assertThat(dbHash(1)).isEqualTo(originalHash);
  }

  // 3 (새 규칙 위반이 현재 비밀번호 확인보다 먼저)
  @Test
  void 현재_비밀번호가_틀려도_새_규칙_위반이_먼저라_비밀번호_메시지로_400이다() throws Exception {
    // Given
    String token = access(1);

    // When
    ResultActions result = patchPassword(token, passwordJson("wrong999", "abc1234"));

    // Then
    응답은_400(result, "INVALID_INPUT", PASSWORD_MESSAGE);
    assertThat(dbHash(1)).isEqualTo(originalHash);
  }

  // 3
  @Test
  void 두_칸_다_null이면_비밀번호_메시지로_400이다() throws Exception {
    // Given
    String token = access(1);

    // When
    ResultActions result = patchPassword(token, passwordJson(null, null));

    // Then
    응답은_400(result, "INVALID_INPUT", PASSWORD_MESSAGE);
    assertThat(dbHash(1)).isEqualTo(originalHash);
  }

  // 3
  @Test
  void 본문이_빈_객체면_비밀번호_메시지로_400이다() throws Exception {
    // Given
    String token = access(1);

    // When
    ResultActions result = patchPassword(token, "{}");

    // Then
    응답은_400(result, "INVALID_INPUT", PASSWORD_MESSAGE);
    assertThat(dbHash(1)).isEqualTo(originalHash);
  }

  // 4 (null, 틀림, 빈 값, 뒤 공백 9자)
  @ParameterizedTest
  @NullSource
  @ValueSource(strings = {"wrong999", "", "abcd1234 "})
  void 현재_비밀번호가_맞지_않으면_400_INVALID_CURRENT_PASSWORD이고_해시는_그대로다(String current) throws Exception {
    // Given 새 비밀번호는 규칙에 맞다
    String token = access(1);

    // When
    ResultActions result = patchPassword(token, passwordJson(current, NEW_PASSWORD));

    // Then
    응답은_400(result, "INVALID_CURRENT_PASSWORD", "현재 비밀번호가 맞지 않아요");
    assertThat(dbHash(1)).isEqualTo(originalHash);
  }

  // 5
  @Test
  void 현재_비밀번호가_100바이트로_길어도_500이_아니라_400_INVALID_CURRENT_PASSWORD다() throws Exception {
    // Given 100자(영문·숫자라 100바이트)의 현재 비밀번호
    String longCurrent = "a1".repeat(50);
    assertThat(longCurrent.getBytes(StandardCharsets.UTF_8)).hasSize(100);
    String token = access(1);

    // When
    ResultActions result = patchPassword(token, passwordJson(longCurrent, NEW_PASSWORD));

    // Then
    응답은_400(result, "INVALID_CURRENT_PASSWORD", "현재 비밀번호가 맞지 않아요");
    assertThat(dbHash(1)).isEqualTo(originalHash);
  }

  // 6
  @Test
  void 새_비밀번호가_현재와_같으면_400이고_해시는_그대로다() throws Exception {
    // Given
    String token = access(1);

    // When
    ResultActions result = patchPassword(token, passwordJson(PASSWORD, PASSWORD));

    // Then
    응답은_400(result, "INVALID_INPUT", "현재 비밀번호와 다른 비밀번호를 입력해 주세요");
    assertThat(dbHash(1)).isEqualTo(originalHash);
  }

  // 7 (회귀 보호)
  @Test
  void 본문이_없으면_일반_400이다() throws Exception {
    // Given
    String token = access(1);

    // When 본문 없음
    ResultActions result =
        mockMvc.perform(
            patch("/api/members/me/password")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON));

    // Then
    응답은_400(result, "INVALID_INPUT", "요청 값이 올바르지 않습니다.");
    assertThat(dbHash(1)).isEqualTo(originalHash);
  }

  // 8 (맞는 입력, 틀린 입력)
  @ParameterizedTest
  @ValueSource(strings = {"맞는입력", "틀린입력"})
  void 탈퇴한_회원은_입력이_맞든_틀리든_401이고_해시는_그대로다(String kind) throws Exception {
    // Given 탈퇴(INACTIVE) 회원 3의 유효한 Access
    String token = access(3);
    String hashBefore = dbHash(3);
    String json =
        kind.equals("맞는입력") ? passwordJson(PASSWORD, NEW_PASSWORD) : passwordJson(PASSWORD, "abc");

    // When / Then
    응답은_401_UNAUTHORIZED(patchPassword(token, json));
    assertThat(dbHash(3)).isEqualTo(hashBefore);
  }

  // 10 (회귀 보호)
  @Test
  void Authorization_헤더가_없으면_401이다() throws Exception {
    // When / Then
    응답은_401_UNAUTHORIZED(
        mockMvc.perform(
            patch("/api/members/me/password")
                .contentType(MediaType.APPLICATION_JSON)
                .content(passwordJson(PASSWORD, NEW_PASSWORD))));
  }
}
