package com.ssafy.bidalarm.member.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import com.ssafy.bidalarm.global.auth.RefreshTokenProvider;
import java.time.LocalDateTime;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** FR-USER-05.5 탈퇴 DELETE /api/members/me. H2. */
@SpringBootTest
@AutoConfigureMockMvc
class MemberWithdrawTest {

  private static final String PASSWORD = "abcd1234";
  private static final LocalDateTime FUTURE = LocalDateTime.of(2099, 12, 10, 10, 0, 0);

  @Autowired MockMvc mockMvc;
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
    insertRefresh(1, "raw-a");
    insertRefresh(1, "raw-b");
    insertRefresh(2, "raw-lee");
    insertRefresh(3, "raw-gone");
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

  private String statusOf(long id) {
    return jdbc.queryForObject("SELECT status FROM member WHERE id = ?", String.class, id);
  }

  private int rows(long id) {
    return jdbc.queryForObject(
        "SELECT COUNT(*) FROM refresh_token WHERE member_id = ?", Integer.class, id);
  }

  private int count(String table) {
    return jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
  }

  private MvcResult withdraw(String accessToken, String jsonBody) throws Exception {
    MockHttpServletRequestBuilder req = delete("/api/members/me");
    if (accessToken != null) {
      req.header("Authorization", "Bearer " + accessToken);
    }
    if (jsonBody != null) {
      req.contentType(MediaType.APPLICATION_JSON).content(jsonBody);
    }
    return mockMvc.perform(req).andReturn();
  }

  private String pw(String value) {
    return "{\"password\":" + (value == null ? "null" : "\"" + value + "\"") + "}";
  }

  private void 비밀번호_오류_400이고_그대로다(MvcResult r) throws Exception {
    assertThat(r.getResponse().getStatus()).isEqualTo(400);
    assertThat(r.getResponse().getContentAsString())
        .contains("INVALID_CURRENT_PASSWORD")
        .contains("현재 비밀번호가 맞지 않아요");
    assertThat(r.getResponse().getHeader("Set-Cookie")).isNull();
    assertThat(statusOf(1)).isEqualTo("ACTIVE");
    assertThat(rows(1)).isEqualTo(2);
  }

  // 1
  @Test
  void 맞는_비밀번호로_탈퇴하면_INACTIVE이고_Refresh가_지워지고_쿠키가_만료된다() throws Exception {
    // Given 김철수 Access, 김철수 행 2개, 이영희 행 1개

    // When
    MvcResult result = withdraw(access(1), pw(PASSWORD));

    // Then
    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    assertThat(result.getResponse().getContentAsString())
        .containsPattern("\"data\":\\{\"rejoinableOn\":\"\\d{4}-\\d{2}-\\d{2}\"\\}");
    assertThat(statusOf(1)).isEqualTo("INACTIVE");
    assertThat(rows(1)).isZero();
    assertThat(result.getResponse().getHeader("Set-Cookie"))
        .contains("refresh_token=")
        .contains("Max-Age=0")
        .contains("Path=/api/auth")
        .contains("HttpOnly");
    assertThat(count("member")).isEqualTo(3);
    assertThat(count("company")).isEqualTo(1);
    assertThat(statusOf(2)).isEqualTo("ACTIVE");
    assertThat(rows(2)).isEqualTo(1);
  }

  // 2
  @Test
  void 탈퇴_뒤_같은_이메일로_로그인은_401_가입은_409_중복확인은_사용불가다() throws Exception {
    // Given 탈퇴한 김철수
    assertThat(withdraw(access(1), pw(PASSWORD)).getResponse().getStatus()).isEqualTo(200);

    // When / Then
    mockMvc
        .perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"kim@a.com\",\"password\":\"abcd1234\"}"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("INVALID_CREDENTIALS"));
    mockMvc
        .perform(
            post("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"email\":\"kim@a.com\",\"password\":\"abcd1234\","
                        + "\"name\":\"새사람\",\"companyName\":\"새회사\"}"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error.code").value("EMAIL_ALREADY_EXISTS"));
    mockMvc
        .perform(get("/api/auth/email-check").param("email", "kim@a.com"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.available").value(false));
  }

  // 3
  @Test
  void Refresh_행이_없어도_탈퇴하면_200이고_INACTIVE이며_쿠키를_지운다() throws Exception {
    // Given 김철수 행 0개
    jdbc.update("DELETE FROM refresh_token WHERE member_id = 1");

    // When
    MvcResult result = withdraw(access(1), pw(PASSWORD));

    // Then
    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    assertThat(statusOf(1)).isEqualTo("INACTIVE");
    assertThat(result.getResponse().getHeader("Set-Cookie")).contains("Max-Age=0");
  }

  // 4
  @Test
  void 비밀번호가_틀리면_400이고_ACTIVE_행_그대로_쿠키_없음() throws Exception {
    // When
    MvcResult result = withdraw(access(1), pw("abcd1235"));

    // Then
    비밀번호_오류_400이고_그대로다(result);
  }

  // 5
  @Test
  void 비밀번호가_null이면_400이고_그대로다() throws Exception {
    비밀번호_오류_400이고_그대로다(withdraw(access(1), pw(null)));
  }

  // 5
  @Test
  void 비밀번호가_빈_문자열이면_400이고_그대로다() throws Exception {
    비밀번호_오류_400이고_그대로다(withdraw(access(1), pw("")));
  }

  // 5
  @Test
  void 본문이_빈_객체이면_400이고_그대로다() throws Exception {
    비밀번호_오류_400이고_그대로다(withdraw(access(1), "{}"));
  }

  // 5
  @Test
  void 비밀번호_앞뒤에_공백이_있으면_400이고_그대로다() throws Exception {
    비밀번호_오류_400이고_그대로다(withdraw(access(1), pw(" abcd1234 ")));
  }

  // 6
  @Test
  void 본문이_없으면_400이고_그대로다() throws Exception {
    비밀번호_오류_400이고_그대로다(withdraw(access(1), null));
  }

  private void 탈퇴자는_401이고_행_그대로다(MvcResult r) throws Exception {
    assertThat(r.getResponse().getStatus()).isEqualTo(401);
    assertThat(r.getResponse().getContentAsString()).contains("UNAUTHORIZED");
    assertThat(r.getResponse().getHeader("Set-Cookie")).isNull();
    assertThat(rows(3)).isEqualTo(1);
  }

  // 7
  @Test
  void 탈퇴자가_맞는_비밀번호로_탈퇴하면_401이다() throws Exception {
    탈퇴자는_401이고_행_그대로다(withdraw(access(3), pw(PASSWORD)));
  }

  // 7
  @Test
  void 탈퇴자가_틀린_비밀번호로_탈퇴하면_401이다() throws Exception {
    탈퇴자는_401이고_행_그대로다(withdraw(access(3), pw("abcd1235")));
  }

  // 7
  @Test
  void 탈퇴자가_본문_없이_탈퇴하면_401이다() throws Exception {
    탈퇴자는_401이고_행_그대로다(withdraw(access(3), null));
  }

  // 8
  @Test
  void 같은_Access로_두_번_탈퇴하면_두_번째는_401이다() throws Exception {
    // Given
    String token = access(1);

    // When
    MvcResult first = withdraw(token, pw(PASSWORD));
    MvcResult second = withdraw(token, pw(PASSWORD));

    // Then
    assertThat(first.getResponse().getStatus()).isEqualTo(200);
    assertThat(second.getResponse().getStatus()).isEqualTo(401);
  }

  // 9 (회귀 보호)
  @Test
  void Access_없이_탈퇴하면_401이다() throws Exception {
    // When
    MvcResult result = withdraw(null, pw(PASSWORD));

    // Then
    assertThat(result.getResponse().getStatus()).isEqualTo(401);
    assertThat(statusOf(1)).isEqualTo("ACTIVE");
  }
}
