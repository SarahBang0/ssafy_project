package com.ssafy.bidalarm.follow.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** FR-FOLLOW-03.3 기관 팔로우 취소 DELETE /api/agencies/{agencyCode}/follow. H2. */
@SpringBootTest
@AutoConfigureMockMvc
class AgencyFollowDeleteTest {

  @Autowired MockMvc mockMvc;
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
        "2026-12-01 09:00:00");
  }

  private String access(long memberId) {
    return accessTokenProvider.issue(memberId, 10, "MEMBER").token();
  }

  private ResultActions unfollow(String agencyCode, String accessToken) throws Exception {
    var request = delete(java.net.URI.create("/api/agencies/" + agencyCode + "/follow"));
    if (accessToken != null) {
      request.header("Authorization", "Bearer " + accessToken);
    }
    return mockMvc.perform(request);
  }

  private int followCount() {
    return jdbc.queryForObject("SELECT COUNT(*) FROM agency_follow", Integer.class);
  }

  private int followCount(long memberId) {
    return jdbc.queryForObject(
        "SELECT COUNT(*) FROM agency_follow WHERE member_id = ? AND agency_id = 101",
        Integer.class,
        memberId);
  }

  // 1
  @Test
  void 팔로우한_기관을_취소하면_200과_팔로잉_아님이고_내_행만_없어진다() throws Exception {
    // Given 회원 1·2가 A1을 팔로우
    insertFollow(1);
    insertFollow(2);

    // When
    ResultActions result = unfollow("A1", access(1));

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.following").value(false));
    assertThat(followCount(1)).isZero();
    assertThat(followCount(2)).isEqualTo(1);
  }

  // 2
  @Test
  void 팔로우하지_않은_기관이나_없는_코드를_취소해도_200이고_팔로잉_아님이다() throws Exception {
    // Given 회원 2만 A1을 팔로우
    insertFollow(2);
    String token = access(1);

    // When / Then
    for (String code : new String[] {"A1", "NOPE"}) {
      unfollow(code, token)
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.data.following").value(false));
    }
    assertThat(followCount()).isEqualTo(1);
  }

  // 3 (회귀 보호: 401은 기존 보안 필터가 만든다. 탈퇴 회원 확인은 서비스에서 해야 하는 부분)
  @Test
  void 로그인이_없거나_잘못됐거나_탈퇴한_회원이면_401이고_행은_그대로다() throws Exception {
    // Given 탈퇴한 회원 4가 A1을 팔로우한 채 남은 Access
    insertFollow(4);
    String gone = access(4);

    // When / Then
    unfollow("A1", null).andExpect(status().isUnauthorized());
    unfollow("A1", "not-a-token").andExpect(status().isUnauthorized());
    unfollow("A1", gone)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    assertThat(followCount(4)).isEqualTo(1);
  }
}
