package com.ssafy.bidalarm.follow.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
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

/** FR-FOLLOW-01.13 내 팔로잉 목록 GET /api/me/following. H2 + 고정 시계(KST 2026-12-08 12:00). */
@SpringBootTest
@AutoConfigureMockMvc
class MyFollowingTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final long A = 10; // 나(1번)와 동료(2번)가 속한 회사
  private static final long B = 20; // 내가 9시에 팔로우
  private static final long C = 30; // 내가 10시에 팔로우
  private static final long D = 40; // 동료만 팔로우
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
    insertCompany(B, "나설비", "설비 공사", "부산광역시");
    insertCompany(C, "가전기", "전기 공사", "대전광역시");
    insertCompany(D, "동료가팔로우", "건설업", "광주광역시");
    insertCompany(E, "휴면전기", "전기 공사", "인천광역시");
    insertMember(1, A, "me@member.test", "ACTIVE");
    insertMember(2, A, "peer@member.test", "ACTIVE");
    insertMember(3, B, "b@member.test", "ACTIVE");
    insertMember(4, C, "c@member.test", "ACTIVE");
    insertMember(5, D, "d@member.test", "ACTIVE");
    insertMember(6, E, "e@member.test", "INACTIVE");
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

  private ResultActions following(String accessToken, String... params) throws Exception {
    MockHttpServletRequestBuilder request = get("/api/me/following");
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

  private List<Long> ids(JsonNode items) {
    List<Long> ids = new ArrayList<>();
    items.forEach(item -> ids.add(item.path("companyId").asLong()));
    return ids;
  }

  private JsonNode line(JsonNode items, long companyId) {
    for (JsonNode item : items) {
      if (item.path("companyId").asLong() == companyId) {
        return item;
      }
    }
    return null;
  }

  // 1
  @Test
  void 내가_팔로우한_회사만_최신순으로_나오고_following은_true이며_followedAt은_내_시각이다() throws Exception {
    // Given 내가 B(9시)·C(10시), 동료가 D를 팔로우
    follow(1, B, "2026-12-03 09:00:00");
    follow(1, C, "2026-12-03 10:00:00");
    follow(2, D, "2026-12-03 11:00:00");

    // When
    ResultActions result = following(access(1, A));

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true));
    JsonNode data = data(result);
    JsonNode items = data.path("items");
    assertThat(ids(items)).containsExactly(C, B);
    JsonNode b = line(items, B);
    assertThat(b.path("companyName").asText()).isEqualTo("나설비");
    assertThat(b.path("industry").asText()).isEqualTo("설비 공사");
    assertThat(b.path("regionName").asText()).isEqualTo("부산광역시");
    assertThat(b.path("following").asBoolean()).isTrue();
    assertThat(b.path("followedAt").asText()).isEqualTo("2026-12-03T09:00:00+09:00");
    List<String> keys = new ArrayList<>();
    b.fieldNames().forEachRemaining(keys::add);
    assertThat(keys)
        .contains("companyId", "companyName", "industry", "regionName", "following", "followedAt");
    assertThat(data.path("totalCount").asInt()).isEqualTo(2);
  }

  // 2
  @Test
  void 회원이_모두_탈퇴한_회사는_탈퇴한_회사_줄로_남고_업종과_지역은_null이다() throws Exception {
    // Given 내가 E를 팔로우 (E의 company.name은 아직 원래 이름)
    follow(1, E, "2026-12-03 09:00:00");

    // When
    JsonNode items = data(following(access(1, A))).path("items");

    // Then
    JsonNode e = line(items, E);
    assertThat(e).isNotNull();
    assertThat(e.path("companyName").asText()).isEqualTo("탈퇴한 회사");
    assertThat(e.path("industry").isNull()).isTrue();
    assertThat(e.path("regionName").isNull()).isTrue();
    assertThat(e.path("companyId").asLong()).isEqualTo(E);
  }

  // 3
  @Test
  void 탈퇴한_회사_줄을_팔로우_취소하면_다음_목록에서_사라진다() throws Exception {
    // Given 내가 E를 팔로우 중이고 목록에 E가 있다
    follow(1, E, "2026-12-03 09:00:00");
    String token = access(1, A);
    assertThat(ids(data(following(token)).path("items"))).containsExactly(E);

    // When
    mockMvc
        .perform(
            delete("/api/companies/" + E + "/follow").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());

    // Then
    JsonNode items = data(following(token)).path("items");
    assertThat(line(items, E)).isNull();
  }

  // 4-1
  @Test
  void sort_oldest는_팔로우_시각_오름차순이다() throws Exception {
    // Given
    follow(1, B, "2026-12-03 09:00:00");
    follow(1, C, "2026-12-03 10:00:00");

    // When
    JsonNode items = data(following(access(1, A), "sort", "oldest")).path("items");

    // Then
    assertThat(ids(items)).containsExactly(B, C);
  }

  // 4-2
  @Test
  void sort_name은_회사명_오름차순이다() throws Exception {
    // Given 가전기(C)·나설비(B), 회원이 모두 탈퇴한 E는 원래 이름이 맨 앞(「가가휴면」)이지만
    // 표시 이름 「탈퇴한 회사」 기준으로 선다 (#986 예진 리뷰 참고 1)
    jdbc.update("UPDATE company SET name = '가가휴면' WHERE id = ?", E);
    follow(1, B, "2026-12-03 09:00:00");
    follow(1, C, "2026-12-03 10:00:00");
    follow(1, E, "2026-12-03 11:00:00");

    // When
    JsonNode items = data(following(access(1, A), "sort", "name")).path("items");

    // Then
    assertThat(ids(items)).containsExactly(C, B, E);
  }

  // 5
  @Test
  void 팔로우가_없으면_200_빈_items와_totalCount_0이다() throws Exception {
    // When
    ResultActions result = following(access(1, A));

    // Then
    result.andExpect(status().isOk());
    JsonNode data = data(result);
    assertThat(data.path("items").isArray()).isTrue();
    assertThat(data.path("items").size()).isEqualTo(0);
    assertThat(data.path("totalCount").asInt()).isEqualTo(0);
  }

  // 6 (비로그인·잘못된 토큰은 회귀 보호, 탈퇴 회원 확인은 서비스에서 해야 하는 부분)
  @Test
  void 로그인이_없거나_잘못됐거나_탈퇴한_회원이면_모두_401이다() throws Exception {
    // Given 탈퇴 회원 6번의 남은 Access
    String gone = access(6, E);

    // When / Then
    following(null).andExpect(status().isUnauthorized());
    following("not-a-token").andExpect(status().isUnauthorized());
    following(gone)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
  }

  // 7
  @Test
  void sort가_foo면_400_INVALID_INPUT이다() throws Exception {
    // When / Then
    following(access(1, A), "sort", "foo")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }
}
