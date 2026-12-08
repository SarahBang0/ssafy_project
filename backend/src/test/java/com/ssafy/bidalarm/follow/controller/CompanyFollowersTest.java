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

/**
 * FR-FOLLOW-01.12 회사 팔로워 목록 GET /api/companies/{companyId}/followers. H2 + 고정 시계(KST 2026-12-08
 * 12:00).
 */
@SpringBootTest
@AutoConfigureMockMvc
class CompanyFollowersTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final long A = 10; // 팔로워: ACTIVE 동료 둘 + 탈퇴 하나
  private static final long B = 20; // 팔로우 받는 회사
  private static final long C = 30; // 팔로워
  private static final long D = 40; // 탈퇴 회원만 팔로우
  private static final long E = 50; // 회원이 모두 탈퇴한 회사
  private static final long F = 60; // 팔로워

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
    insertCompany(A, "다설비", "설비 공사", "서울특별시");
    insertCompany(B, "라마바설비", "설비 공사", "부산광역시");
    insertCompany(C, "가전기", "전기 공사", "대전광역시");
    insertCompany(D, "탈퇴만건설", "건설업", "광주광역시");
    insertCompany(E, "휴면전기", null, null);
    insertCompany(F, "나토목", "토목 공사", "인천광역시");
    insertMember(1, A, "a1@member.test", "ACTIVE");
    insertMember(2, A, "a2@member.test", "ACTIVE");
    insertMember(3, A, "a3@member.test", "INACTIVE");
    insertMember(4, B, "b@member.test", "ACTIVE");
    insertMember(5, C, "c@member.test", "ACTIVE");
    insertMember(6, D, "d@member.test", "INACTIVE");
    insertMember(7, E, "e@member.test", "INACTIVE");
    insertMember(8, F, "f@member.test", "ACTIVE");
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

  private ResultActions followers(String companyId, String accessToken, String... params)
      throws Exception {
    MockHttpServletRequestBuilder request = get("/api/companies/" + companyId + "/followers");
    for (int i = 0; i < params.length; i += 2) {
      request.param(params[i], params[i + 1]);
    }
    if (accessToken != null) {
      request.header("Authorization", "Bearer " + accessToken);
    }
    return mockMvc.perform(request);
  }

  private ResultActions followers(long companyId, String... params) throws Exception {
    return followers(String.valueOf(companyId), null, params);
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
  void 팔로워는_회사_단위_한_줄이고_followedAt은_가장_이른_시각이며_totalCount는_카드_수와_같다() throws Exception {
    // Given A 동료 둘(10시·11시)과 C(9시)가 B를 팔로우
    follow(1, B, "2026-12-03 10:00:00");
    follow(2, B, "2026-12-03 11:00:00");
    follow(5, B, "2026-12-03 09:00:00");
    // F는 다른 회사(C)만 팔로우한다: B의 팔로워 줄에 나오면 안 된다 (#985 예진 리뷰 참고 1)
    follow(8, C, "2026-12-03 08:00:00");

    // When
    ResultActions result = followers(B);

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true));
    JsonNode data = data(result);
    JsonNode items = data.path("items");
    assertThat(items.size()).isEqualTo(2);
    assertThat(line(items, F)).isNull();
    JsonNode a = line(items, A);
    assertThat(a).isNotNull();
    assertThat(a.path("companyName").asText()).isEqualTo("다설비");
    assertThat(a.path("industry").asText()).isEqualTo("설비 공사");
    assertThat(a.path("regionName").asText()).isEqualTo("서울특별시");
    assertThat(a.path("following").asBoolean()).isFalse();
    assertThat(a.path("followedAt").asText()).isEqualTo("2026-12-03T10:00:00+09:00");
    List<String> keys = new ArrayList<>();
    a.fieldNames().forEachRemaining(keys::add);
    assertThat(keys)
        .contains("companyId", "companyName", "industry", "regionName", "following", "followedAt");
    assertThat(data.path("totalCount").asInt()).isEqualTo(2);
    int cardCount = data(mockMvc.perform(get("/api/companies/" + B))).path("followerCount").asInt();
    assertThat(data.path("totalCount").asInt()).isEqualTo(cardCount);
  }

  // 2
  @Test
  void 탈퇴_회원의_더_이른_팔로우는_followedAt에_쓰지_않는다() throws Exception {
    // Given A의 탈퇴 회원이 8시, ACTIVE가 10시에 팔로우
    follow(3, B, "2026-12-03 08:00:00");
    follow(1, B, "2026-12-03 10:00:00");

    // When
    JsonNode items = data(followers(B)).path("items");

    // Then
    assertThat(items.size()).isEqualTo(1);
    assertThat(line(items, A).path("followedAt").asText()).isEqualTo("2026-12-03T10:00:00+09:00");
  }

  // 3
  @Test
  void 탈퇴_회원의_팔로우만_있는_회사는_줄이_없다() throws Exception {
    // Given D는 탈퇴 회원의 팔로우만, C는 ACTIVE
    follow(6, B, "2026-12-03 09:00:00");
    follow(5, B, "2026-12-03 10:00:00");

    // When
    JsonNode items = data(followers(B)).path("items");

    // Then
    assertThat(ids(items)).containsExactly(C);
  }

  // 4
  @Test
  void following은_보는_사람_개인_기준이고_자기_회사_줄과_비로그인은_false다() throws Exception {
    // Given 보는 사람(A 소속 1번)이 B와 C를 팔로우, C도 B를 팔로우
    follow(1, B, "2026-12-03 10:00:00");
    follow(5, B, "2026-12-03 09:00:00");
    follow(1, C, "2026-12-03 12:00:00");

    // When
    JsonNode login = data(followers(String.valueOf(B), access(1, A))).path("items");
    JsonNode anonymous = data(followers(B)).path("items");

    // Then
    assertThat(line(login, C).path("following").asBoolean()).isTrue();
    assertThat(line(login, A).path("following").asBoolean()).isFalse();
    assertThat(line(anonymous, C).path("following").asBoolean()).isFalse();
    assertThat(line(anonymous, A).path("following").asBoolean()).isFalse();
  }

  // 5
  @Test
  void sort가_없으면_followedAt_내림차순이고_같으면_회사_번호_큰_것이_먼저다() throws Exception {
    // Given A·C는 같은 시각, F는 더 이른 시각
    follow(1, B, "2026-12-03 10:00:00");
    follow(5, B, "2026-12-03 10:00:00");
    follow(8, B, "2026-12-03 08:00:00");

    // When
    JsonNode items = data(followers(B)).path("items");

    // Then
    assertThat(ids(items)).containsExactly(C, A, F);
  }

  // 6
  @Test
  void sort_oldest는_오름차순이고_같으면_회사_번호_작은_것이_먼저다() throws Exception {
    // Given
    follow(1, B, "2026-12-03 10:00:00");
    follow(5, B, "2026-12-03 10:00:00");
    follow(8, B, "2026-12-03 12:00:00");

    // When
    JsonNode items = data(followers(B, "sort", "oldest")).path("items");

    // Then
    assertThat(ids(items)).containsExactly(A, C, F);
  }

  // 7
  @Test
  void sort_name은_회사명_오름차순이다() throws Exception {
    // Given 이름 다설비(A)·가전기(C)·나토목(F)
    follow(1, B, "2026-12-03 10:00:00");
    follow(5, B, "2026-12-03 11:00:00");
    follow(8, B, "2026-12-03 12:00:00");

    // When
    JsonNode items = data(followers(B, "sort", "name")).path("items");

    // Then
    assertThat(ids(items)).containsExactly(C, F, A);
  }

  // 8
  @Test
  void sort가_foo면_400_INVALID_INPUT이고_빈_값이면_200_최신순이다() throws Exception {
    // Given
    follow(1, B, "2026-12-03 10:00:00");
    follow(5, B, "2026-12-03 11:00:00");

    // When / Then
    followers(B, "sort", "foo")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
    ResultActions empty = followers(B, "sort", "");
    empty.andExpect(status().isOk());
    assertThat(ids(data(empty).path("items"))).containsExactly(C, A);
  }

  // 9
  @Test
  void 팔로워_3개_size_2_page_2는_한_줄이고_totalCount는_3이다() throws Exception {
    // Given
    follow(1, B, "2026-12-03 10:00:00");
    follow(5, B, "2026-12-03 11:00:00");
    follow(8, B, "2026-12-03 12:00:00");

    // When
    JsonNode data = data(followers(B, "size", "2", "page", "2"));

    // Then
    assertThat(data.path("items").size()).isEqualTo(1);
    assertThat(data.path("page").asInt()).isEqualTo(2);
    assertThat(data.path("size").asInt()).isEqualTo(2);
    assertThat(data.path("totalCount").asInt()).isEqualTo(3);
  }

  // 10
  @Test
  void 회원이_모두_탈퇴한_회사는_404_COMPANY_NOT_FOUND다() throws Exception {
    // When / Then
    followers(E)
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("COMPANY_NOT_FOUND"));
  }
}
