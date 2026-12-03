package com.ssafy.bidalarm.member.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.LinkedHashMap;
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

/** FR-ADMIN-01.1 관리자 구분. H2 + 고정 시계(KST 2026-12-01 10:00). */
@SpringBootTest
@AutoConfigureMockMvc
class MemberAdminFlagTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String PASSWORD = "abcd1234";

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
  @Autowired PasswordEncoder passwordEncoder;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    // 1: 관리자(admin 칸을 TRUE로 지정), 2: 일반 회원(admin 칸을 적지 않음)
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status, admin)"
            + " VALUES (1, 10, 'admin@a.com', ?, '관리자', 'OWNER', 'ACTIVE', TRUE)",
        passwordEncoder.encode(PASSWORD));
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (2, 10, 'user@a.com', ?, '일반인', 'MEMBER', 'ACTIVE')",
        passwordEncoder.encode(PASSWORD));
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

  private ResultActions login(String email) throws Exception {
    Map<String, String> body = new LinkedHashMap<>();
    body.put("email", email);
    body.put("password", PASSWORD);
    return mockMvc.perform(
        post("/api/auth/login")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(body)));
  }

  private String accessOf(MvcResult login) throws Exception {
    return objectMapper
        .readTree(login.getResponse().getContentAsString())
        .path("data")
        .path("accessToken")
        .asText();
  }

  private Cookie refreshCookieOf(MvcResult login) {
    return login.getResponse().getCookie("refresh_token");
  }

  private ResultActions refresh(Cookie cookie) throws Exception {
    return mockMvc.perform(post("/api/auth/refresh").cookie(cookie));
  }

  private ResultActions me(String accessToken) throws Exception {
    return mockMvc.perform(get("/api/members/me").header("Authorization", "Bearer " + accessToken));
  }

  private ResultActions patchMe(String accessToken, Map<String, Object> body) throws Exception {
    return mockMvc.perform(
        patch("/api/members/me")
            .header("Authorization", "Bearer " + accessToken)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(body)));
  }

  private boolean dbAdmin(long id) {
    return jdbc.queryForObject("SELECT admin FROM member WHERE id = ?", Boolean.class, id);
  }

  // 1
  @Test
  void 관리자_회원이_로그인하면_admin이_true이고_role은_OWNER_그대로다() throws Exception {
    // When
    ResultActions result = login("admin@a.com");

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.member.admin").value(true))
        .andExpect(jsonPath("$.data.member.role").value("OWNER"));
  }

  // 2
  @Test
  void 관리자_회원이_재발급받으면_admin이_true이다() throws Exception {
    // Given 관리자가 로그인해서 받은 Refresh 쿠키
    Cookie cookie = refreshCookieOf(login("admin@a.com").andReturn());

    // When
    ResultActions result = refresh(cookie);

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.data.member.admin").value(true));
  }

  // 3
  @Test
  void 관리자_회원의_내_정보_조회에_admin이_true로_온다() throws Exception {
    // Given
    String access = accessOf(login("admin@a.com").andReturn());

    // When
    ResultActions result = me(access);

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.data.admin").value(true));
  }

  // 4 (회귀 보호)
  @Test
  void admin을_적지_않은_일반_회원은_로그인_재발급_내_정보_모두_admin이_false다() throws Exception {
    // Given / When 로그인
    MvcResult login =
        login("user@a.com")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.member.admin").value(false))
            .andReturn();

    // Then 재발급 · 내 정보
    refresh(refreshCookieOf(login))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.member.admin").value(false));
    me(accessOf(login)).andExpect(status().isOk()).andExpect(jsonPath("$.data.admin").value(false));
  }

  // 5
  @Test
  void 관리자였다가_DB에서_FALSE로_바뀌면_같은_토큰으로도_admin이_false다() throws Exception {
    // Given 관리자로 로그인(true 확인) 뒤 DB에서 FALSE로 바꿈
    MvcResult login =
        login("admin@a.com").andExpect(jsonPath("$.data.member.admin").value(true)).andReturn();
    jdbc.update("UPDATE member SET admin = FALSE WHERE id = 1");

    // When / Then 같은 Refresh로 재발급, 같은 Access로 내 정보
    refresh(refreshCookieOf(login))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.member.admin").value(false));
    me(accessOf(login)).andExpect(status().isOk()).andExpect(jsonPath("$.data.admin").value(false));
  }

  // 6 (회귀 보호)
  @Test
  void 가입_요청에_admin_true가_들어_있어도_일반_회원으로_가입된다() throws Exception {
    // Given
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("email", "new@a.com");
    body.put("password", PASSWORD);
    body.put("name", "신규");
    body.put("companyName", "새회사");
    body.put("admin", true);

    // When
    ResultActions result =
        mockMvc.perform(
            post("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)));

    // Then
    result.andExpect(status().isCreated()).andExpect(jsonPath("$.data.member.admin").value(false));
    Boolean stored =
        jdbc.queryForObject("SELECT admin FROM member WHERE email = 'new@a.com'", Boolean.class);
    assertThat(stored).isFalse();
  }

  // 7
  @Test
  void 관리자가_이름을_수정해도_admin은_true로_유지된다() throws Exception {
    // Given
    String access = accessOf(login("admin@a.com").andReturn());
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("name", "새이름");

    // When
    ResultActions result = patchMe(access, body);

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.name").value("새이름"))
        .andExpect(jsonPath("$.data.admin").value(true));
    assertThat(dbAdmin(1)).isTrue();
  }

  // 8 (회귀 보호)
  @Test
  void 일반_회원이_이름_수정_본문에_admin_true를_넣어도_false다() throws Exception {
    // Given
    String access = accessOf(login("user@a.com").andReturn());
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("name", "새이름");
    body.put("admin", true);

    // When
    ResultActions result = patchMe(access, body);

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.data.admin").value(false));
    assertThat(dbAdmin(2)).isFalse();
  }
}
