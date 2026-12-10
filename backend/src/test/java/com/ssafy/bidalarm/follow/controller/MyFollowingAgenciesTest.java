package com.ssafy.bidalarm.follow.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** FR-FOLLOW-03.5 내가 팔로우한 기관 목록 GET /api/me/following-agencies. H2. */
@SpringBootTest
@AutoConfigureMockMvc
class MyFollowingAgenciesTest {

  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired JdbcTemplate jdbc;
  @Autowired AccessTokenProvider accessTokenProvider;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    insertMember(1, "m1@member.test", "ACTIVE");
    insertMember(2, "m2@member.test", "ACTIVE");
    insertMember(4, "gone@member.test", "INACTIVE");
    jdbc.update("INSERT INTO agency (id, code, name) VALUES (101, 'A1', '기관1')");
    jdbc.update("INSERT INTO agency (id, code, name) VALUES (102, 'A2', '기관2')");
    jdbc.update("INSERT INTO agency (id, code, name) VALUES (103, 'A3', '기관3')");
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

  private void follow(long memberId, long agencyId, String at) {
    jdbc.update(
        "INSERT INTO agency_follow (member_id, agency_id, created_at) VALUES (?, ?, ?)",
        memberId,
        agencyId,
        at);
  }

  private String access(long memberId) {
    return accessTokenProvider.issue(memberId, 10, "MEMBER").token();
  }

  private ResultActions list(String accessToken, String... params) throws Exception {
    MockHttpServletRequestBuilder request = get("/api/me/following-agencies");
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

  private List<String> codes(JsonNode items) {
    List<String> codes = new ArrayList<>();
    items.forEach(item -> codes.add(item.path("agencyCode").asText()));
    return codes;
  }

  // 1
  @Test
  void 내가_팔로우한_기관만_최신순으로_나오고_줄에는_코드_이름_followedAt이_있다() throws Exception {
    // Given 내가 A1(T1)·A2(T2), 동료가 A3을 팔로우
    follow(1, 101, "2026-12-03 09:00:00");
    follow(1, 102, "2026-12-03 10:00:00");
    follow(2, 103, "2026-12-03 11:00:00");

    // When
    ResultActions result = list(access(1));

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true));
    JsonNode data = data(result);
    JsonNode items = data.path("items");
    assertThat(codes(items)).containsExactly("A2", "A1");
    JsonNode first = items.get(0);
    assertThat(first.path("agencyName").asText()).isEqualTo("기관2");
    assertThat(first.path("followedAt").asText()).isEqualTo("2026-12-03T10:00:00+09:00");
    List<String> keys = new ArrayList<>();
    first.fieldNames().forEachRemaining(keys::add);
    assertThat(keys).containsExactlyInAnyOrder("agencyCode", "agencyName", "followedAt");
    assertThat(data.path("page").asInt()).isEqualTo(1);
    assertThat(data.path("size").asInt()).isEqualTo(20);
    assertThat(data.path("totalCount").asInt()).isEqualTo(2);
  }

  // 2
  @Test
  void 팔로우가_없으면_200_빈_items와_totalCount_0이다() throws Exception {
    // When
    ResultActions result = list(access(1));

    // Then
    result.andExpect(status().isOk());
    JsonNode data = data(result);
    assertThat(data.path("items").isArray()).isTrue();
    assertThat(data.path("items").size()).isEqualTo(0);
    assertThat(data.path("totalCount").asInt()).isEqualTo(0);
  }

  // 3
  @Test
  void page와_size로_쪽을_나누고_범위를_넘으면_빈_items와_전체_개수를_돌려준다() throws Exception {
    // Given
    follow(1, 101, "2026-12-03 09:00:00");
    follow(1, 102, "2026-12-03 10:00:00");
    String token = access(1);

    // When
    JsonNode second = data(list(token, "page", "2", "size", "1"));
    JsonNode beyond = data(list(token, "page", "9", "size", "1"));

    // Then
    assertThat(codes(second.path("items"))).containsExactly("A1");
    assertThat(beyond.path("items").size()).isEqualTo(0);
    assertThat(beyond.path("totalCount").asInt()).isEqualTo(2);
  }

  // 4
  @Test
  void page가_0이거나_size가_101이면_400_INVALID_INPUT이다() throws Exception {
    // Given
    String token = access(1);

    // When / Then
    for (String[] params : new String[][] {{"page", "0"}, {"size", "101"}}) {
      list(token, params)
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.success").value(false))
          .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
    }
  }

  // 5 (비로그인·잘못된 토큰은 회귀 보호, 탈퇴 회원 확인은 서비스에서 해야 하는 부분)
  @Test
  void 로그인이_없거나_잘못됐거나_탈퇴한_회원이면_모두_401이다() throws Exception {
    // Given 탈퇴 회원 4번의 남은 Access
    String gone = access(4);

    // When / Then
    list(null).andExpect(status().isUnauthorized());
    list("not-a-token").andExpect(status().isUnauthorized());
    list(gone)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
  }
}
