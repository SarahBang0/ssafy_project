package com.ssafy.bidalarm.follow.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.follow.mapper.AgencyFollowMapper;
import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.dao.DataRetrievalFailureException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * FR-FOLLOW-03.2 기관 팔로우 POST /api/agencies/{agencyCode}/follow. H2 + 고정 시계(KST 2026-12-10
 * 12:00:00.700).
 */
@SpringBootTest
@AutoConfigureMockMvc
class AgencyFollowCreateTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String NOT_FOUND_MSG = "기관을 찾을 수 없어요";

  @TestConfiguration
  static class TestBeans {
    @Bean
    @Primary
    Clock fixedClock() {
      return Clock.fixed(Instant.parse("2026-12-10T03:00:00.700Z"), KST);
    }
  }

  @Autowired MockMvc mockMvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired SqlSessionTemplate sqlSession;
  @Autowired AccessTokenProvider accessTokenProvider;

  @MockitoSpyBean AgencyFollowMapper agencyFollowMapper;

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

  private void insertFollow(long memberId, String createdAt) {
    jdbc.update(
        "INSERT INTO agency_follow (member_id, agency_id, created_at) VALUES (?, 101, ?)",
        memberId,
        createdAt);
  }

  private String access(long memberId) {
    return accessTokenProvider.issue(memberId, 10, "MEMBER").token();
  }

  private ResultActions follow(String agencyCode, String accessToken) throws Exception {
    var request = post(java.net.URI.create("/api/agencies/" + agencyCode + "/follow"));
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

  private Timestamp createdAtOf(long memberId) {
    return jdbc.queryForObject(
        "SELECT created_at FROM agency_follow WHERE member_id = ?", Timestamp.class, memberId);
  }

  private void expectNotFound(ResultActions r) throws Exception {
    r.andExpect(status().isNotFound())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("AGENCY_NOT_FOUND"))
        .andExpect(jsonPath("$.error.message").value(NOT_FOUND_MSG));
  }

  // 1
  @Test
  void 있는_기관을_팔로우하면_200과_팔로잉_응답이고_행이_생기며_시각은_고정_시계의_KST_초다() throws Exception {
    // Given 회원 1, 기관 A1
    String token = access(1);

    // When
    ResultActions result = follow("A1", token);

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.following").value(true))
        .andExpect(jsonPath("$.data.alreadyFollowing").value(false));
    assertThat(followCount()).isEqualTo(1);
    assertThat(followCount(1)).isEqualTo(1);
    assertThat(createdAtOf(1).toLocalDateTime())
        .isEqualTo(LocalDateTime.of(2026, 12, 10, 12, 0, 0));
  }

  // 2
  @Test
  void 이미_팔로우한_기관을_다시_팔로우하면_이미_팔로우_중이고_행과_시각은_그대로다() throws Exception {
    // Given
    insertFollow(1, "2026-12-01 09:00:00");

    // When
    ResultActions result = follow("A1", access(1));

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.following").value(true))
        .andExpect(jsonPath("$.data.alreadyFollowing").value(true));
    assertThat(followCount()).isEqualTo(1);
    assertThat(createdAtOf(1).toLocalDateTime()).isEqualTo(LocalDateTime.of(2026, 12, 1, 9, 0, 0));
  }

  // 3
  @Test
  void 없는_코드는_대소문자_공백_한글_점이_달라도_404이고_행이_생기지_않는다() throws Exception {
    // Given
    String token = access(1);

    // When / Then
    for (String code : new String[] {"NOPE", "a1", "%20A1", "%EA%B8%B0%EA%B4%80", "A.1"}) {
      expectNotFound(follow(code, token));
    }
    assertThat(followCount()).isZero();
  }

  // 4-a
  @Test
  void 넣는_순간_유일_키에_걸리면_200_이미_팔로우_중이다() throws Exception {
    // Given 확인할 때는 없었는데 넣기 직전에 다른 요청이 같은 행을 넣는다 (동시 요청 흉내)
    doAnswer(
            invocation -> {
              sqlSession
                  .getMapper(AgencyFollowMapper.class)
                  .insert(
                      invocation.getArgument(0),
                      invocation.getArgument(1),
                      invocation.getArgument(2));
              throw new DuplicateKeyException("uk_agency_follow_member_agency");
            })
        .when(agencyFollowMapper)
        .insert(anyLong(), anyLong(), any());

    // When
    ResultActions result = follow("A1", access(1));

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.following").value(true))
        .andExpect(jsonPath("$.data.alreadyFollowing").value(true));
    assertThat(followCount()).isEqualTo(1);
  }

  // 4-b
  @Test
  void 넣다가_유일_키가_아닌_DB_오류가_나면_삼키지_않고_500이다() throws Exception {
    // Given
    doThrow(new DataRetrievalFailureException("boom"))
        .when(agencyFollowMapper)
        .insert(anyLong(), anyLong(), any());

    // When
    ResultActions result = follow("A1", access(1));

    // Then
    result
        .andExpect(status().isInternalServerError())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INTERNAL_ERROR"));
    assertThat(followCount()).isZero();
  }

  // 5 (회귀 보호: 401은 기존 보안 필터가 만든다. 탈퇴 회원 확인은 서비스에서 해야 하는 부분)
  @Test
  void 로그인이_없거나_잘못됐거나_탈퇴한_회원이면_있는_기관도_없는_기관도_401이고_행이_생기지_않는다() throws Exception {
    // Given 탈퇴한 회원(4)의 남은 Access
    String gone = access(4);

    // When / Then
    follow("A1", null).andExpect(status().isUnauthorized());
    follow("A1", "not-a-token").andExpect(status().isUnauthorized());
    for (String code : new String[] {"A1", "NOPE"}) {
      follow(code, gone)
          .andExpect(status().isUnauthorized())
          .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    }
    assertThat(followCount()).isZero();
  }

  // 6
  @Test
  void 동료가_이미_팔로우한_기관도_내가_팔로우하면_이미_팔로우_중이_아니고_행이_둘이다() throws Exception {
    // Given 회원 2가 이미 A1을 팔로우
    insertFollow(2, "2026-12-01 09:00:00");

    // When
    ResultActions result = follow("A1", access(1));

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.following").value(true))
        .andExpect(jsonPath("$.data.alreadyFollowing").value(false));
    assertThat(followCount()).isEqualTo(2);
  }
}
