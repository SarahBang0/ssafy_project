package com.ssafy.bidalarm.member.service;

import static com.ssafy.bidalarm.member.controller.GoogleSignupFixtures.KST;
import static com.ssafy.bidalarm.member.controller.GoogleSignupFixtures.T1200;
import static com.ssafy.bidalarm.member.controller.GoogleSignupFixtures.signupRequest;
import static com.ssafy.bidalarm.member.service.MemberPurgeFixtures.insertCompany;
import static com.ssafy.bidalarm.member.service.MemberPurgeFixtures.row;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.member.client.GoogleAccount;
import com.ssafy.bidalarm.member.client.GoogleClient;
import java.time.Clock;
import java.time.LocalDate;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * FR-USER-10.3 탈퇴 30일 뒤 지우기가 member_oauth도 지우는지 (케이스 9). 시계는 2026-12-03 12:00 KST 고정. 11-03 탈퇴 =
 * 30일째(지움), 11-04 탈퇴 = 29일째(안 지움). 비밀번호 없는 회원이라 password_hash가 NULL인 행이 필요하다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class MemberPurgeGoogleTest {

  @TestConfiguration
  static class FixedClockConfig {
    @Bean
    @Primary
    Clock fixedClock() {
      return Clock.fixed(T1200, KST);
    }
  }

  @MockitoBean GoogleClient googleClient;

  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired JdbcTemplate jdbc;
  @Autowired MemberPurgeService service;

  @BeforeEach
  void setUp() {
    MemberPurgeFixtures.clean(jdbc);
    for (long id : new long[] {1, 2, 3}) {
      insertCompany(jdbc, 10 + id);
    }
    insertGoogleMember(1, "kim@gmail.com", "INACTIVE", LocalDate.of(2026, 11, 3));
    insertGoogleMember(2, "lee@gmail.com", "INACTIVE", LocalDate.of(2026, 11, 4));
    insertGoogleMember(3, "park@gmail.com", "ACTIVE", null);
  }

  @AfterEach
  void tearDown() {
    MemberPurgeFixtures.clean(jdbc);
  }

  /** 비밀번호 없는 구글 회원 + 연결 행. 회사 id는 10 + 회원 id. */
  private void insertGoogleMember(long id, String email, String status, LocalDate withdrawnOn) {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status,"
            + " withdrawn_on, updated_at) VALUES (?, ?, ?, NULL, '구글회원', 'OWNER', ?, ?, ?)",
        id,
        10 + id,
        email,
        status,
        withdrawnOn,
        MemberPurgeFixtures.OLD);
    jdbc.update(
        "INSERT INTO member_oauth (member_id, provider, provider_user_id) VALUES (?, 'GOOGLE', ?)",
        id,
        "sub-" + id);
  }

  private List<Long> oauthMemberIds() {
    return jdbc.queryForList("SELECT member_id FROM member_oauth ORDER BY member_id", Long.class);
  }

  // 9
  @Test
  void 지우면_30일째_회원의_member_oauth만_없어지고_나머지_둘의_연결은_남는다() {
    // When
    service.purge();

    // Then
    assertThat(oauthMemberIds()).containsExactly(2L, 3L);
  }

  // 9
  @Test
  void 지우면_30일째_회원의_password_hash는_빈_문자열이고_나머지_둘은_그대로다() {
    // Given
    Map<String, Object> before2 = row(jdbc, 2);
    Map<String, Object> before3 = row(jdbc, 3);

    // When
    service.purge();

    // Then
    assertThat(row(jdbc, 1).get("password_hash")).isEqualTo("");
    assertThat(row(jdbc, 2)).isEqualTo(before2);
    assertThat(row(jdbc, 3)).isEqualTo(before3);
  }

  // 9
  @Test
  void 지운_뒤_같은_구글_계정으로_로그인하면_SIGNUP_REQUIRED이고_그_확인표로_새_회원_새_회사로_가입된다() throws Exception {
    // Given
    service.purge();
    given(googleClient.verify("code-1", "nonce-1"))
        .willReturn(new GoogleAccount("sub-1", "kim@gmail.com", "구글이름"));

    // When 10.2
    var login =
        mockMvc
            .perform(
                post("/api/auth/google")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"code\":\"code-1\",\"nonce\":\"nonce-1\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.status").value("SIGNUP_REQUIRED"))
            .andReturn();
    String ticket =
        objectMapper.readTree(login.getResponse().getContentAsString()).at("/data/ticket").asText();

    // Then 가입은 201이고 회원·회사 id가 예전(1, 11)과 다르다
    var signup =
        mockMvc
            .perform(signupRequest(objectMapper, ticket, "새이름", "새건설"))
            .andExpect(status().isCreated())
            .andReturn();
    JsonNode member =
        objectMapper.readTree(signup.getResponse().getContentAsString()).at("/data/member");
    assertThat(member.get("id").asLong()).isNotEqualTo(1L);
    assertThat(member.get("companyId").asLong()).isNotEqualTo(11L);
  }
}
