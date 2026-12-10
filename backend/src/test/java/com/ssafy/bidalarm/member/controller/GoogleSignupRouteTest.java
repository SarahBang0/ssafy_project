package com.ssafy.bidalarm.member.controller;

import static com.ssafy.bidalarm.member.controller.GoogleSignupFixtures.EMAIL;
import static com.ssafy.bidalarm.member.controller.GoogleSignupFixtures.SUB;
import static com.ssafy.bidalarm.member.controller.GoogleSignupFixtures.T1200;
import static com.ssafy.bidalarm.member.controller.GoogleSignupFixtures.counts;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.auth.GoogleTicketProvider;
import com.ssafy.bidalarm.global.auth.GoogleTicketProvider.Purpose;
import com.ssafy.bidalarm.member.client.GoogleClient;
import com.ssafy.bidalarm.member.controller.GoogleSignupFixtures.MutableClock;
import java.util.HashMap;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** FR-USER-07.6 구글 가입 세 갈래 (케이스 1~6). */
@SpringBootTest
@AutoConfigureMockMvc
class GoogleSignupRouteTest {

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
  @Autowired GoogleTicketProvider ticketProvider;

  @BeforeEach
  void setUp() {
    GoogleSignupFixtures.clean(jdbc);
    clock.set(T1200);
  }

  @AfterEach
  void tearDown() {
    GoogleSignupFixtures.clean(jdbc);
  }

  private String ticket() {
    return ticketProvider.issue(Purpose.SIGNUP, SUB, EMAIL);
  }

  private ResultActions signup(
      String ticket, String name, String companyName, String memberType, String inviteCode)
      throws Exception {
    Map<String, Object> body = new HashMap<>();
    body.put("ticket", ticket);
    body.put("name", name);
    if (companyName != null) {
      body.put("companyName", companyName);
    }
    if (memberType != null) {
      body.put("memberType", memberType);
    }
    if (inviteCode != null) {
      body.put("inviteCode", inviteCode);
    }
    return mockMvc.perform(
        post("/api/auth/google/signup")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(body)));
  }

  private void insertCompanyWithOwner(long id, String name, String code) {
    jdbc.update("INSERT INTO company (id, name, invite_code) VALUES (?, ?, ?)", id, name, code);
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (?, ?, 'owner@x.com', 'hash', '대표', 'OWNER', 'ACTIVE')",
        id,
        id);
  }

  private void assertNothingCreated(ResultActions result, Map<String, Integer> before)
      throws Exception {
    result.andExpect(header().doesNotExist("Set-Cookie"));
    assertThat(counts(jdbc)).isEqualTo(before);
  }

  // 1
  @Test
  void memberType이_없고_회사명이_있으면_새_회사_OWNER_COMPANY로_가입한다() throws Exception {
    // Given
    String ticket = ticket();

    // When
    ResultActions result = signup(ticket, "홍길동", "가나상사", null, null);

    // Then
    result.andExpect(status().isCreated());
    Map<String, Object> row =
        jdbc.queryForMap(
            "SELECT m.role, m.member_type, c.name AS company_name"
                + " FROM member m JOIN company c ON c.id = m.company_id");
    assertThat(row.get("role")).isEqualTo("OWNER");
    assertThat(row.get("member_type")).isEqualTo("COMPANY");
    assertThat(row.get("company_name")).isEqualTo("가나상사");
    assertThat(counts(jdbc)).containsEntry("company", 1).containsEntry("member_oauth", 1);
  }

  // 2
  @Test
  void 초대_코드로_가입하면_그_회사의_MEMBER가_되고_새_회사는_없다() throws Exception {
    // Given
    insertCompanyWithOwner(10, "가나다건설", "ABCD2345");
    String ticket = ticket();

    // When
    ResultActions result = signup(ticket, "홍길동", null, "COMPANY", "ABCD2345");

    // Then
    result
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.data.member.role").value("MEMBER"))
        .andExpect(jsonPath("$.data.member.companyName").value("가나다건설"));
    Map<String, Object> row =
        jdbc.queryForMap("SELECT company_id, role, member_type FROM member WHERE email = ?", EMAIL);
    assertThat(((Number) row.get("company_id")).longValue()).isEqualTo(10L);
    assertThat(row.get("role")).isEqualTo("MEMBER");
    assertThat(row.get("member_type")).isEqualTo("COMPANY");
    assertThat(counts(jdbc))
        .containsEntry("company", 1)
        .containsEntry("member", 2)
        .containsEntry("member_oauth", 1);
  }

  // 3
  @Test
  void 개인으로_가입하면_이름_회사_하나_OWNER_PERSONAL이다() throws Exception {
    // Given
    String ticket = ticket();

    // When
    ResultActions result = signup(ticket, "홍길동", null, "PERSONAL", null);

    // Then
    result.andExpect(status().isCreated());
    Map<String, Object> row =
        jdbc.queryForMap(
            "SELECT m.role, m.member_type, c.name AS company_name"
                + " FROM member m JOIN company c ON c.id = m.company_id");
    assertThat(row.get("role")).isEqualTo("OWNER");
    assertThat(row.get("member_type")).isEqualTo("PERSONAL");
    assertThat(row.get("company_name")).isEqualTo("홍길동");
    assertThat(counts(jdbc)).containsEntry("company", 1).containsEntry("member_oauth", 1);
  }

  // 4
  @Test
  void 확인표가_틀리면_초대_코드가_틀려도_INVALID_GOOGLE_TICKET이_먼저다() throws Exception {
    // Given
    Map<String, Integer> before = counts(jdbc);

    // When
    ResultActions result = signup("not-a-ticket", "홍길동", null, "COMPANY", "ZZZZ9999");

    // Then
    result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_GOOGLE_TICKET"));
    assertNothingCreated(result, before);
  }

  // 5
  @Test
  void 없는_초대_코드면_400_INVITE_CODE_INVALID이고_아무것도_안_생긴다() throws Exception {
    // Given
    String ticket = ticket();
    Map<String, Integer> before = counts(jdbc);

    // When
    ResultActions result = signup(ticket, "홍길동", null, "COMPANY", "ZZZZ9999");

    // Then
    result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVITE_CODE_INVALID"));
    assertNothingCreated(result, before);
  }

  // 6
  @Test
  void 기업인데_회사명도_코드도_없으면_400_INVALID_INPUT과_07_3_문구다() throws Exception {
    // Given
    String ticket = ticket();
    Map<String, Integer> before = counts(jdbc);

    // When
    ResultActions result = signup(ticket, "홍길동", null, "COMPANY", null);

    // Then
    result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"))
        .andExpect(jsonPath("$.error.message").value("회사명이나 초대 코드 중 하나만 입력해 주세요"));
    assertNothingCreated(result, before);
  }
}
