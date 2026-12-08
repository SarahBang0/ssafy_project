package com.ssafy.bidalarm.follow.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** FR-FOLLOW-01.14 내 회사 팔로워 목록 GET /api/me/followers. H2 + 고정 시계(KST 2026-12-08 12:00). */
@SpringBootTest
@AutoConfigureMockMvc
class MyFollowersTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final long A = 10; // 나(1번)와 동료(2번)가 속한 회사
  private static final long C = 30; // A를 팔로우
  private static final long D = 40; // A를 팔로우
  private static final long E = 50; // 회원이 모두 탈퇴한 회사

  @TestConfiguration
  static class TestBeans {
    @Bean
    @Primary
    Clock fixedClock() {
      return Clock.fixed(Instant.parse("2026-12-08T03:00:00Z"), KST);
    }
  }

  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired JdbcTemplate jdbc;
  @Autowired AccessTokenProvider accessTokenProvider;

  @BeforeEach
  void setUp() {
    clean();
    insertCompany(A, "내회사", "설비 공사", "서울특별시");
    insertCompany(C, "나전기", "전기 공사", "대전광역시");
    insertCompany(D, "가설비", "설비 공사", "광주광역시");
    insertCompany(E, "휴면전기", "전기 공사", "인천광역시");
    insertMember(1, A, "me@member.test", "ACTIVE");
    insertMember(2, A, "peer@member.test", "ACTIVE");
    insertMember(3, C, "c@member.test", "ACTIVE");
    insertMember(4, D, "d@member.test", "ACTIVE");
    insertMember(6, E, "e@member.test", "INACTIVE");
    // C·D가 A를 팔로우, 나는 C를 팔로우 (following 값이 나오게)
    follow(3, A, "2026-12-03 09:00:00");
    follow(4, A, "2026-12-03 10:00:00");
    follow(1, C, "2026-12-03 11:00:00");
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM follow");
    jdbc.update("DELETE FROM refresh_token");
    jdbc.update("DELETE FROM member");
    jdbc.update("DELETE FROM company");
  }

  private void insertCompany(long id, String name, String industry, String region) {
    jdbc.update(
        "INSERT INTO company (id, name, industry, region) VALUES (?, ?, ?, ?)",
        id,
        name,
        industry,
        region);
  }

  private void insertMember(long id, long companyId, String email, String status) {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (?, ?, ?, 'x', '이름', 'OWNER', ?)",
        id,
        companyId,
        email,
        status);
  }

  private void follow(long memberId, long companyId, String at) {
    jdbc.update(
        "INSERT INTO follow (member_id, company_id, created_at) VALUES (?, ?, ?)",
        memberId,
        companyId,
        at);
  }

  private String access(long memberId, long companyId) {
    return accessTokenProvider.issue(memberId, companyId, "OWNER").token();
  }

  private ResultActions call(String path, String accessToken, String... params) throws Exception {
    MockHttpServletRequestBuilder request = get(path);
    for (int i = 0; i < params.length; i += 2) {
      request.param(params[i], params[i + 1]);
    }
    if (accessToken != null) {
      request.header("Authorization", "Bearer " + accessToken);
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
  void 내_회사_팔로워_목록은_내_회사_번호로_01_12를_부른_것과_같다() throws Exception {
    // Given 로그인한 나(A 소속)
    String token = access(1, A);

    // When
    ResultActions mine = call("/api/me/followers", token);
    JsonNode expected = data(call("/api/companies/" + A + "/followers", token));

    // Then
    mine.andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true));
    assertThat(expected.path("items").size()).isEqualTo(2);
    assertThat(data(mine)).isEqualTo(expected);
  }

  // 2
  @Test
  void sort와_size가_01_12와_같게_넘겨진다() throws Exception {
    // Given C의 팔로우를 늦춰 최신순 첫 줄(C)과 이름순 첫 줄(가설비 D)이 다르게 한다 (#987 예진 리뷰 참고 1)
    jdbc.update(
        "UPDATE follow SET created_at = '2026-12-03 12:00:00' WHERE member_id = 3 AND company_id = ?",
        A);
    String token = access(1, A);

    // When
    ResultActions mine = call("/api/me/followers", token, "sort", "name", "size", "1");
    JsonNode expected =
        data(call("/api/companies/" + A + "/followers", token, "sort", "name", "size", "1"));

    // Then
    mine.andExpect(status().isOk());
    assertThat(expected.path("items").size()).isEqualTo(1);
    assertThat(data(mine).path("items").get(0).path("companyId").asLong()).isEqualTo(D);
    assertThat(data(mine)).isEqualTo(expected);
  }

  // 3 (비로그인·잘못된 토큰은 회귀 보호, 탈퇴 회원 확인은 서비스에서 해야 하는 부분)
  @Test
  void 로그인이_없거나_탈퇴한_회원이면_401이다() throws Exception {
    // Given 탈퇴 회원 6번의 남은 Access
    String gone = access(6, E);

    // When / Then
    call("/api/me/followers", null).andExpect(status().isUnauthorized());
    call("/api/me/followers", gone)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
  }
}
