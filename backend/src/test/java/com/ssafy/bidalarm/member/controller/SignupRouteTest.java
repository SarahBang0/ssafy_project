package com.ssafy.bidalarm.member.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** FR-USER-07.4 이메일 가입이 갈래대로 회사 정하기. H2 + 고정 시계(KST 2026-12-01 10:00). */
@SpringBootTest
@AutoConfigureMockMvc
class SignupRouteTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String INVITE_MESSAGE = "초대 코드가 올바르지 않아요";
  private static final String COMBO_MESSAGE = "회사명이나 초대 코드 중 하나만 입력해 주세요";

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
  @Autowired ObjectMapper objectMapper;

  @BeforeEach
  void setUp() {
    clean();
    // 회사 A: 코드 K7MX4QPA, 대표 ACTIVE / 회사 B: 코드 B2NX5RTC, 대표 INACTIVE
    insertCompanyWithOwner(1, "에이건설", "K7MX4QPA", "owner-a@b.com", "ACTIVE");
    insertCompanyWithOwner(2, "비건설", "B2NX5RTC", "owner-b@b.com", "INACTIVE");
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

  private void insertCompanyWithOwner(
      long id, String name, String inviteCode, String email, String status) {
    jdbc.update(
        "INSERT INTO company (id, name, invite_code) VALUES (?, ?, ?)", id, name, inviteCode);
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (?, ?, ?, 'unused-hash', '대표', 'OWNER', ?)",
        id,
        id,
        email,
        status);
  }

  private String body(String email, String companyName, String memberType, String inviteCode)
      throws Exception {
    Map<String, String> map = new LinkedHashMap<>();
    map.put("email", email);
    map.put("password", "abcd1234");
    map.put("name", "홍길동");
    if (companyName != null) {
      map.put("companyName", companyName);
    }
    if (memberType != null) {
      map.put("memberType", memberType);
    }
    if (inviteCode != null) {
      map.put("inviteCode", inviteCode);
    }
    return objectMapper.writeValueAsString(map);
  }

  private ResultActions signup(String json) throws Exception {
    return mockMvc.perform(
        post("/api/auth/signup").contentType(MediaType.APPLICATION_JSON).content(json));
  }

  private int count(String table) {
    return jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
  }

  private Map<String, Object> newMember() {
    return jdbc.queryForMap("SELECT * FROM member WHERE email = 'new@b.com'");
  }

  private void assertInviteInvalid(ResultActions result) throws Exception {
    result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVITE_CODE_INVALID"))
        .andExpect(jsonPath("$.error.message").value(INVITE_MESSAGE));
  }

  // 1
  @Test
  void memberType_없이_회사명만_보내면_새_회사의_OWNER_COMPANY로_가입된다() throws Exception {
    // When
    ResultActions result = signup(body("new@b.com", "가나다건설", null, null));

    // Then
    result.andExpect(status().isCreated());
    assertThat(count("company")).isEqualTo(3);
    Map<String, Object> member = newMember();
    assertThat(member.get("ROLE")).isEqualTo("OWNER");
    assertThat(member.get("MEMBER_TYPE")).isEqualTo("COMPANY");
    assertThat(member.get("COMPANY_ID")).isNotIn(1L, 2L);
  }

  // 2
  @Test
  void COMPANY와_공백_소문자_코드면_회사_A의_MEMBER로_가입되고_회사는_늘지_않는다() throws Exception {
    // When
    ResultActions result = signup(body("new@b.com", null, "COMPANY", " k7mx4qpa "));

    // Then
    result
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.data.member.companyId").value(1))
        .andExpect(jsonPath("$.data.member.companyName").value("에이건설"))
        .andExpect(jsonPath("$.data.member.role").value("MEMBER"));
    assertThat(count("company")).isEqualTo(2);
    Map<String, Object> member = newMember();
    assertThat(member.get("ROLE")).isEqualTo("MEMBER");
    assertThat(member.get("MEMBER_TYPE")).isEqualTo("COMPANY");
    assertThat(member.get("COMPANY_ID")).isEqualTo(1L);
  }

  // 3
  @Test
  void PERSONAL과_상호를_보내면_그_상호의_새_회사_OWNER_PERSONAL로_가입된다() throws Exception {
    // When
    ResultActions result = signup(body("new@b.com", "한빛상사", "PERSONAL", null));

    // Then
    result.andExpect(status().isCreated());
    assertThat(count("company")).isEqualTo(3);
    Map<String, Object> member = newMember();
    assertThat(member.get("ROLE")).isEqualTo("OWNER");
    assertThat(member.get("MEMBER_TYPE")).isEqualTo("PERSONAL");
    String companyName =
        jdbc.queryForObject(
            "SELECT name FROM company WHERE id = ?", String.class, member.get("COMPANY_ID"));
    assertThat(companyName).isEqualTo("한빛상사");
  }

  // 3
  @Test
  void PERSONAL이고_상호가_없으면_가입_이름이_회사명이_된다() throws Exception {
    // When
    ResultActions result = signup(body("new@b.com", null, "PERSONAL", null));

    // Then
    result.andExpect(status().isCreated());
    assertThat(count("company")).isEqualTo(3);
    Map<String, Object> member = newMember();
    assertThat(member.get("ROLE")).isEqualTo("OWNER");
    assertThat(member.get("MEMBER_TYPE")).isEqualTo("PERSONAL");
    String companyName =
        jdbc.queryForObject(
            "SELECT name FROM company WHERE id = ?", String.class, member.get("COMPANY_ID"));
    assertThat(companyName).isEqualTo("홍길동");
  }

  // 4
  @Test
  void 없는_코드면_400_INVITE_CODE_INVALID이고_행이_늘지_않는다() throws Exception {
    // When
    ResultActions result = signup(body("new@b.com", null, "COMPANY", "ZZZZZZZZ"));

    // Then
    assertInviteInvalid(result);
    assertThat(count("member")).isEqualTo(2);
    assertThat(count("company")).isEqualTo(2);
  }

  // 4
  @Test
  void 코드가_7자면_400_INVITE_CODE_INVALID이고_행이_늘지_않는다() throws Exception {
    // When
    ResultActions result = signup(body("new@b.com", null, "COMPANY", "K7MX4QP"));

    // Then
    assertInviteInvalid(result);
    assertThat(count("member")).isEqualTo(2);
    assertThat(count("company")).isEqualTo(2);
  }

  // 5
  @Test
  void 재발급_전_옛_코드면_400_INVITE_CODE_INVALID이다() throws Exception {
    // Given
    jdbc.update("UPDATE company SET invite_code = 'NEWC0DE9' WHERE id = 1");

    // When
    ResultActions result = signup(body("new@b.com", null, "COMPANY", "K7MX4QPA"));

    // Then
    assertInviteInvalid(result);
    assertThat(count("member")).isEqualTo(2);
  }

  // 6
  @Test
  void 대표가_INACTIVE인_회사의_코드면_400_INVITE_CODE_INVALID이다() throws Exception {
    // When
    ResultActions result = signup(body("new@b.com", null, "COMPANY", "B2NX5RTC"));

    // Then
    assertInviteInvalid(result);
    assertThat(count("member")).isEqualTo(2);
  }

  // 7
  @Test
  void 이미_있는_이메일이면_틀린_코드여도_409_EMAIL_ALREADY_EXISTS이다() throws Exception {
    // When
    ResultActions result = signup(body("owner-a@b.com", null, "COMPANY", "ZZZZZZZZ"));

    // Then
    result
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error.code").value("EMAIL_ALREADY_EXISTS"));
  }

  // 8
  @Test
  void COMPANY에_회사명과_코드를_둘_다_보내면_틀린_코드여도_400_INVALID_INPUT이다() throws Exception {
    // When
    ResultActions result = signup(body("new@b.com", "가나다건설", "COMPANY", "ZZZZZZZZ"));

    // Then
    result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"))
        .andExpect(jsonPath("$.error.message").value(COMBO_MESSAGE));
  }

  // 9
  @Test
  void 코드_가입이_실패하면_쿠키도_리프레시_토큰_행도_없다() throws Exception {
    // Given
    int tokensBefore = count("refresh_token");

    // When
    ResultActions result = signup(body("new@b.com", null, "COMPANY", "ZZZZZZZZ"));

    // Then
    assertInviteInvalid(result);
    assertThat(result.andReturn().getResponse().getHeader("Set-Cookie")).isNull();
    assertThat(count("refresh_token")).isEqualTo(tokensBefore);
  }
}
