package com.ssafy.bidalarm.member.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import com.ssafy.bidalarm.global.auth.RefreshTokenProvider;
import com.ssafy.bidalarm.member.client.GoogleAccount;
import com.ssafy.bidalarm.member.client.GoogleClient;
import java.time.LocalDateTime;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** FR-USER-10.5 비밀번호 없는 회원의 탈퇴·로그인·비밀번호 변경과 내 정보 hasPassword. H2. */
@SpringBootTest
@AutoConfigureMockMvc
class PasswordlessMemberTest {

  private static final String PASSWORD = "abcd1234";
  private static final String DUMMY_HASH =
      "$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy";
  private static final LocalDateTime FUTURE = LocalDateTime.of(2099, 12, 10, 10, 0, 0);
  private static final String CODE = "auth-code";
  private static final String NONCE = "nonce-abc";

  @MockitoBean GoogleClient googleClient;
  @MockitoSpyBean PasswordEncoder passwordEncoder;

  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired JdbcTemplate jdbc;
  @Autowired AccessTokenProvider accessTokenProvider;
  @Autowired RefreshTokenProvider refreshTokenProvider;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    // 1: 비밀번호 없음, 2: 비밀번호 있음, 3: 비밀번호 없는 INACTIVE
    insertMember(1, "goo@a.com", null, "ACTIVE");
    insertMember(2, "pw@a.com", "hash-with-password", "ACTIVE");
    insertMember(3, "gone@a.com", null, "INACTIVE");
    insertRefresh(1, "raw-a");
    insertRefresh(1, "raw-b");
    insertRefresh(2, "raw-pw");
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM member_oauth");
    jdbc.update("DELETE FROM refresh_token");
    jdbc.update("DELETE FROM member");
    jdbc.update("DELETE FROM company");
  }

  private void insertMember(long id, String email, String hash, String status) {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (?, 10, ?, ?, '홍길동', 'OWNER', ?)",
        id,
        email,
        hash,
        status);
  }

  private void insertRefresh(long memberId, String raw) {
    jdbc.update(
        "INSERT INTO refresh_token (member_id, token_hash, expires_at) VALUES (?, ?, ?)",
        memberId,
        refreshTokenProvider.hash(raw),
        FUTURE);
  }

  private void insertOauth(long memberId, String sub) {
    jdbc.update(
        "INSERT INTO member_oauth (member_id, provider, provider_user_id) VALUES (?, 'GOOGLE', ?)",
        memberId,
        sub);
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

  private MvcResult withdraw(long memberId, String jsonBody) throws Exception {
    MockHttpServletRequestBuilder req =
        delete("/api/members/me").header("Authorization", "Bearer " + access(memberId));
    if (jsonBody != null) {
      req.contentType(MediaType.APPLICATION_JSON).content(jsonBody);
    }
    return mockMvc.perform(req).andReturn();
  }

  private static String emailJson(String email) {
    return "{\"email\":" + (email == null ? "null" : "\"" + email + "\"") + "}";
  }

  // 1
  @Test
  void 비밀번호_없는_회원이_자기_이메일을_보내면_탈퇴되고_Refresh가_지워지고_쿠키가_만료된다() throws Exception {
    // Given 비밀번호 없는 ACTIVE 회원 1 (Refresh 행 2개)

    // When
    MvcResult result = withdraw(1, emailJson("goo@a.com"));

    // Then
    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    assertThat(result.getResponse().getContentAsString())
        .containsPattern("\"data\":\\{\"rejoinableOn\":\"\\d{4}-\\d{2}-\\d{2}\"\\}");
    assertThat(statusOf(1)).isEqualTo("INACTIVE");
    assertThat(
            jdbc.queryForObject(
                "SELECT withdrawn_on FROM member WHERE id = 1", java.sql.Date.class))
        .isNotNull();
    assertThat(rows(1)).isZero();
    assertThat(result.getResponse().getHeader("Set-Cookie"))
        .contains("refresh_token=")
        .contains("Max-Age=0");
  }

  // 2
  @Test
  void 이메일_앞뒤_공백과_대문자가_달라도_탈퇴된다() throws Exception {
    // Given 같은 회원

    // When
    MvcResult result = withdraw(1, emailJson("  GOO@A.com "));

    // Then
    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    assertThat(statusOf(1)).isEqualTo("INACTIVE");
  }

  static Stream<Arguments> 틀린_본문() {
    return Stream.of(
        Arguments.of("다른 이메일", "{\"email\":\"other@a.com\"}"),
        Arguments.of("null", "{\"email\":null}"),
        Arguments.of("빈 문자열", "{\"email\":\"\"}"),
        Arguments.of("형식 오류", "{\"email\":\"not-an-email\"}"),
        Arguments.of("password만", "{\"password\":\"abcd1234\"}"),
        Arguments.of("본문 없음", null));
  }

  // 3
  @ParameterizedTest(name = "{0}")
  @MethodSource("틀린_본문")
  void 비밀번호_없는_회원이_이메일을_틀리게_보내면_400_EMAIL_MISMATCH이고_그대로다(String label, String body)
      throws Exception {
    // Given 비밀번호 없는 회원 1

    // When
    MvcResult result = withdraw(1, body);

    // Then
    assertThat(result.getResponse().getStatus()).isEqualTo(400);
    assertThat(result.getResponse().getContentAsString())
        .contains("EMAIL_MISMATCH")
        .contains("가입한 이메일과 달라요");
    assertThat(statusOf(1)).isEqualTo("ACTIVE");
    assertThat(rows(1)).isEqualTo(2);
  }

  // 4
  @Test
  void 비밀번호_있는_회원이_이메일만_보내면_400_INVALID_CURRENT_PASSWORD이고_그대로다() throws Exception {
    // Given 비밀번호 있는 회원 2

    // When
    MvcResult result = withdraw(2, emailJson("pw@a.com"));

    // Then
    assertThat(result.getResponse().getStatus()).isEqualTo(400);
    assertThat(result.getResponse().getContentAsString()).contains("INVALID_CURRENT_PASSWORD");
    assertThat(statusOf(2)).isEqualTo("ACTIVE");
    assertThat(rows(2)).isEqualTo(1);
  }

  // 5 (회귀 보호)
  @Test
  void 비밀번호_없는_회원이_깨진_JSON을_보내면_400_INVALID_INPUT이다() throws Exception {
    // Given 비밀번호 없는 회원 1

    // When
    MvcResult result = withdraw(1, "{\"email\":");

    // Then
    assertThat(result.getResponse().getStatus()).isEqualTo(400);
    assertThat(result.getResponse().getContentAsString()).contains("INVALID_INPUT");
    assertThat(statusOf(1)).isEqualTo("ACTIVE");
  }

  // 6
  @Test
  void 비밀번호_없는_INACTIVE_회원은_Access가_유효해도_401이다() throws Exception {
    // Given 비밀번호 없는 INACTIVE 회원 3

    // When
    MvcResult result = withdraw(3, emailJson("gone@a.com"));

    // Then
    assertThat(result.getResponse().getStatus()).isEqualTo(401);
  }

  // 7
  @Test
  void 비밀번호_없이_탈퇴한_구글_회원이_같은_구글_계정으로_로그인하면_WITHDRAWN이다() throws Exception {
    // Given 구글이 이어진 회원 1이 탈퇴함
    insertOauth(1, "sub-1");
    given(googleClient.verify(CODE, NONCE))
        .willReturn(new GoogleAccount("sub-1", "goo@gmail.com", "구글이름"));
    assertThat(withdraw(1, emailJson("goo@a.com")).getResponse().getStatus()).isEqualTo(200);

    // When
    MvcResult result =
        mockMvc
            .perform(
                post("/api/auth/google")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"code\":\"" + CODE + "\",\"nonce\":\"" + NONCE + "\"}"))
            .andReturn();

    // Then
    JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
    assertThat(body.path("data").path("status").asText()).isEqualTo("WITHDRAWN");
  }

  // 8
  @Test
  void 비밀번호_없는_회원이_비밀번호를_바꾸면_400_INVALID_CURRENT_PASSWORD이고_NULL_그대로다() throws Exception {
    // Given 비밀번호 없는 회원 1, 규칙에 맞는 새 비밀번호

    // When
    MvcResult result =
        mockMvc
            .perform(
                patch("/api/members/me/password")
                    .header("Authorization", "Bearer " + access(1))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"currentPassword\":\"abcd1234\",\"newPassword\":\"newpass99\"}"))
            .andReturn();

    // Then
    assertThat(result.getResponse().getStatus()).isEqualTo(400);
    assertThat(result.getResponse().getContentAsString()).contains("INVALID_CURRENT_PASSWORD");
    assertThat(jdbc.queryForObject("SELECT password_hash FROM member WHERE id = 1", String.class))
        .isNull();
  }

  // 9
  @Test
  void 비밀번호_없는_회원이_로그인하면_401이고_더미_해시와_한_번_비교한다() throws Exception {
    // Given 비밀번호 없는 회원 1

    // When
    MvcResult result =
        mockMvc
            .perform(
                post("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"email\":\"goo@a.com\",\"password\":\"abcd1234\"}"))
            .andReturn();

    // Then
    assertThat(result.getResponse().getStatus()).isEqualTo(401);
    assertThat(result.getResponse().getContentAsString()).contains("INVALID_CREDENTIALS");
    verify(passwordEncoder, times(1)).matches(anyString(), eq(DUMMY_HASH));
  }

  // 10
  @ParameterizedTest(name = "{0} -> hasPassword={2}")
  @MethodSource("비밀번호_유무")
  void 내_정보의_hasPassword는_비밀번호_유무를_따른다(String label, long memberId, boolean expected)
      throws Exception {
    // Given 회원 1(없음), 2(있음), 4(있고 구글 연결도 있음)
    insertMember(4, "both@a.com", "hash-with-password", "ACTIVE");
    insertOauth(4, "sub-4");

    // When
    String json =
        mockMvc
            .perform(get("/api/members/me").header("Authorization", "Bearer " + access(memberId)))
            .andReturn()
            .getResponse()
            .getContentAsString();

    // Then
    JsonNode data = objectMapper.readTree(json).path("data");
    assertThat(data.has("hasPassword")).isTrue();
    assertThat(data.get("hasPassword").asBoolean()).isEqualTo(expected);
  }

  static Stream<Arguments> 비밀번호_유무() {
    return Stream.of(
        Arguments.of("비밀번호 없음", 1L, false),
        Arguments.of("비밀번호 있음", 2L, true),
        Arguments.of("비밀번호 있고 구글 연결", 4L, true));
  }

  // 11 (회귀)
  @Test
  void 로그인_응답의_member에는_hasPassword_키가_없다() throws Exception {
    // Given 비밀번호 있는 회원 (실제 해시)
    jdbc.update(
        "UPDATE member SET password_hash = ? WHERE id = 2", passwordEncoder.encode(PASSWORD));

    // When
    String json =
        mockMvc
            .perform(
                post("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"email\":\"pw@a.com\",\"password\":\"" + PASSWORD + "\"}"))
            .andReturn()
            .getResponse()
            .getContentAsString();

    // Then
    JsonNode member = objectMapper.readTree(json).path("data").path("member");
    assertThat(member.isObject()).isTrue();
    assertThat(member.has("hasPassword")).isFalse();
  }
}
