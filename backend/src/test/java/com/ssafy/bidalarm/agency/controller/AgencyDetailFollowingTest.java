package com.ssafy.bidalarm.agency.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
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
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/**
 * FR-FOLLOW-03.4 기관 상세 GET /api/agencies/{agencyCode}의 following. H2 + 고정 시계(KST 2026-12-10 12:00).
 */
@SpringBootTest
@AutoConfigureMockMvc
class AgencyDetailFollowingTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");

  @TestConfiguration
  static class TestBeans {
    @Bean
    @Primary
    Clock fixedClock() {
      return Clock.fixed(Instant.parse("2026-12-10T03:00:00Z"), KST);
    }
  }

  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired JdbcTemplate jdbc;
  @Autowired AccessTokenProvider accessTokenProvider;

  @Value("${auth.jwt.secret}")
  String secret;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    insertMember(1, "m1@member.test", "ACTIVE");
    insertMember(2, "m2@member.test", "ACTIVE");
    insertMember(4, "gone@member.test", "INACTIVE");
    jdbc.update("INSERT INTO agency (id, code, name) VALUES (101, 'A1', '기관1')");
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM agency_follow");
    jdbc.update("DELETE FROM refresh_token");
    jdbc.update("DELETE FROM member");
    jdbc.update("DELETE FROM company");
    jdbc.update("DELETE FROM agency_review");
    jdbc.update("DELETE FROM agency");
  }

  private void insertMember(long id, String email, String status) {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (?, 10, ?, 'x', '회원', 'MEMBER', ?)",
        id,
        email,
        status);
  }

  private void insertFollow(long memberId) {
    jdbc.update(
        "INSERT INTO agency_follow (member_id, agency_id, created_at) VALUES (?, 101, ?)",
        memberId,
        "2026-12-09 10:00:00");
  }

  private String access(long memberId) {
    return accessTokenProvider.issue(memberId, 10, "MEMBER").token();
  }

  private ResultActions detail(String token) throws Exception {
    var request = MockMvcRequestBuilders.get(URI.create("/api/agencies/A1"));
    if (token != null) {
      request.header("Authorization", "Bearer " + token);
    }
    return mockMvc.perform(request);
  }

  private JsonNode data(ResultActions result) throws Exception {
    return objectMapper
        .readTree(result.andReturn().getResponse().getContentAsString())
        .path("data");
  }

  // 1
  @Test
  void 내가_팔로우한_기관의_상세는_following_true다() throws Exception {
    // Given
    insertFollow(1);

    // When
    ResultActions result = detail(access(1));

    // Then
    result.andExpect(status().isOk());
    JsonNode following = data(result).path("following");
    assertThat(following.isBoolean()).isTrue();
    assertThat(following.asBoolean(false)).isTrue();
  }

  // 2
  @Test
  void 팔로우하지_않았거나_같은_회사_동료만_팔로우하면_following_false다() throws Exception {
    // When 아무도 팔로우하지 않음
    JsonNode none = data(detail(access(1)));

    // Given 같은 회사 동료(2)만 팔로우
    insertFollow(2);

    // When
    JsonNode colleagueOnly = data(detail(access(1)));

    // Then
    for (JsonNode data : new JsonNode[] {none, colleagueOnly}) {
      assertThat(data.path("following").isBoolean()).isTrue();
      assertThat(data.path("following").asBoolean(true)).isFalse();
    }
  }

  // 3
  @Test
  void 비로그인이나_탈퇴한_회원의_남은_Access로_봐도_200이고_following_false다() throws Exception {
    // Given 탈퇴한 회원(4)이 팔로우한 행이 있어도
    insertFollow(4);

    // When / Then
    for (String token : new String[] {null, access(4)}) {
      ResultActions result = detail(token);
      result.andExpect(status().isOk());
      JsonNode following = data(result).path("following");
      assertThat(following.isBoolean()).isTrue();
      assertThat(following.asBoolean(true)).isFalse();
    }
  }

  // 4
  @Test
  void 만료된_Access로_기관_상세를_보면_401이다() throws Exception {
    // Given 어제 발급해 이미 만료된 Access
    Clock past = Clock.fixed(Instant.parse("2026-12-07T00:30:00Z"), KST);
    String expired = new AccessTokenProvider(secret, past).issue(1L, 10L, "MEMBER").token();

    // When / Then
    detail(expired)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
  }
}
