package com.ssafy.bidalarm.follow.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.follow.mapper.FollowMapper;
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
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * FR-FOLLOW-01.3 팔로우 취소 DELETE /api/companies/{companyId}/follow. H2 + 고정 시계(KST 2026-12-05
 * 12:00:00.700).
 */
@SpringBootTest
@AutoConfigureMockMvc
class FollowDeleteTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final long OWN = 10;
  private static final long TARGET = 20;
  private static final long DORMANT = 30;

  @TestConfiguration
  static class TestBeans {
    @Bean
    @Primary
    Clock fixedClock() {
      return Clock.fixed(Instant.parse("2026-12-05T03:00:00.700Z"), KST);
    }
  }

  @Autowired MockMvc mockMvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired AccessTokenProvider accessTokenProvider;

  @MockitoSpyBean FollowMapper followMapper;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    jdbc.update("INSERT INTO company (id, name) VALUES (20, '라마바설비')");
    jdbc.update("INSERT INTO company (id, name) VALUES (30, '사아자전기')");
    insertMember(1, 10, "owner@member.test", "홍길동", "OWNER", "ACTIVE");
    insertMember(3, 20, "third@member.test", "최셋째", "OWNER", "ACTIVE");
    // 탈퇴한 회원(4)
    insertMember(4, 10, "gone@member.test", "김탈퇴", "OWNER", "INACTIVE");
    // 회원이 모두 INACTIVE인 회사 30
    insertMember(5, 30, "dormant@member.test", "정휴면", "OWNER", "INACTIVE");
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    // follow를 member·company보다 먼저 지운다 (외래 키)
    jdbc.update("DELETE FROM follow");
    jdbc.update("DELETE FROM refresh_token");
    jdbc.update("DELETE FROM member");
    jdbc.update("DELETE FROM company");
  }

  private void insertMember(
      long id, long companyId, String email, String name, String role, String status) {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (?, ?, ?, 'x', ?, ?, ?)",
        id,
        companyId,
        email,
        name,
        role,
        status);
  }

  private void insertFollow(long memberId, long companyId, String createdAt) {
    jdbc.update(
        "INSERT INTO follow (member_id, company_id, created_at) VALUES (?, ?, ?)",
        memberId,
        companyId,
        createdAt);
  }

  private String access(long memberId, long companyId, String role) {
    return accessTokenProvider.issue(memberId, companyId, role).token();
  }

  private ResultActions unfollow(String companyId, String accessToken) throws Exception {
    var request = delete("/api/companies/" + companyId + "/follow");
    if (accessToken != null) {
      request.header("Authorization", "Bearer " + accessToken);
    }
    return mockMvc.perform(request);
  }

  private ResultActions unfollow(long companyId, String accessToken) throws Exception {
    return unfollow(String.valueOf(companyId), accessToken);
  }

  private int followCount() {
    return jdbc.queryForObject("SELECT COUNT(*) FROM follow", Integer.class);
  }

  private int followCount(long memberId, long companyId) {
    return jdbc.queryForObject(
        "SELECT COUNT(*) FROM follow WHERE member_id = ? AND company_id = ?",
        Integer.class,
        memberId,
        companyId);
  }

  // 1
  @Test
  void 팔로우한_회사를_취소하면_200과_팔로잉_아님이고_내_행만_없어진다() throws Exception {
    // Given 회사 20을 회원 1·3이 팔로우
    insertFollow(1, TARGET, "2026-12-01 09:00:00");
    insertFollow(3, TARGET, "2026-12-01 10:00:00");

    // When
    ResultActions result = unfollow(TARGET, access(1, OWN, "OWNER"));

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.following").value(false))
        .andExpect(jsonPath("$.data.followerCount").value(1));
    assertThat(followCount(1, TARGET)).isZero();
    assertThat(followCount(3, TARGET)).isEqualTo(1);
  }

  // 01.8-4
  @Test
  void 같은_회사_동료_둘이_팔로우_중이면_내가_취소해도_팔로워_수는_그대로_1이다() throws Exception {
    // Given 회사 10의 회원 1(나)과 동료 6·7(ACTIVE)이 모두 회사 20을 팔로우
    insertMember(6, OWN, "peer6@member.test", "박동료", "MEMBER", "ACTIVE");
    insertMember(7, OWN, "peer7@member.test", "이동료", "MEMBER", "ACTIVE");
    insertFollow(1, TARGET, "2026-12-01 09:00:00");
    insertFollow(6, TARGET, "2026-12-01 10:00:00");
    insertFollow(7, TARGET, "2026-12-01 11:00:00");

    // When
    ResultActions result = unfollow(TARGET, access(1, OWN, "OWNER"));

    // Then 같은 회사는 한 곳으로 센다
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.following").value(false))
        .andExpect(jsonPath("$.data.followerCount").value(1));
  }

  // 2
  @Test
  void 팔로우하지_않은_회사를_취소해도_200이고_행은_그대로다() throws Exception {
    // Given 회사 20을 회원 3만 팔로우
    insertFollow(3, TARGET, "2026-12-01 10:00:00");

    // When
    ResultActions result = unfollow(TARGET, access(1, OWN, "OWNER"));

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.following").value(false))
        .andExpect(jsonPath("$.data.followerCount").value(1));
    assertThat(followCount()).isEqualTo(1);
    assertThat(followCount(3, TARGET)).isEqualTo(1);
  }

  // 3
  @Test
  void 회원이_모두_탈퇴한_회사도_팔로우_중이었으면_취소되어_행이_없어진다() throws Exception {
    // Given 회사 30은 회원이 모두 INACTIVE인데 회원 1이 팔로우 중
    insertFollow(1, DORMANT, "2026-12-01 09:00:00");

    // When
    ResultActions result = unfollow(DORMANT, access(1, OWN, "OWNER"));

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.data.following").value(false));
    assertThat(followCount()).isZero();
  }

  // 4
  @Test
  void 없는_회사_번호는_0과_음수도_200이고_회사_확인을_부르지_않는다() throws Exception {
    // Given
    String token = access(1, OWN, "OWNER");

    // When / Then
    for (String companyId : new String[] {"9999", "0", "-1"}) {
      unfollow(companyId, token)
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.data.following").value(false))
          .andExpect(jsonPath("$.data.followerCount").value(0));
    }
    verify(followMapper, never()).hasActiveMember(anyLong());
  }

  // 5
  @Test
  void 자기_회사_번호로_취소해도_400이_아니라_200이다() throws Exception {
    // When
    ResultActions result = unfollow(OWN, access(1, OWN, "OWNER"));

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.data.following").value(false));
  }

  // 6
  @Test
  void 취소한_뒤_같은_회사를_다시_팔로우하면_새로_팔로우되고_행이_하나다() throws Exception {
    // Given 팔로우했다가 취소
    String token = access(1, OWN, "OWNER");
    insertFollow(1, TARGET, "2026-12-01 09:00:00");
    unfollow(TARGET, token).andExpect(status().isOk());

    // When
    ResultActions result =
        mockMvc.perform(
            post("/api/companies/" + TARGET + "/follow")
                .header("Authorization", "Bearer " + token));

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.following").value(true))
        .andExpect(jsonPath("$.data.alreadyFollowing").value(false));
    assertThat(followCount(1, TARGET)).isEqualTo(1);
  }

  // 7 (회귀 보호: 경로 변수 변환 오류는 기존 예외 처리가 400으로 만든다)
  @Test
  void 번호가_숫자가_아니거나_Long을_넘으면_탈퇴한_회원도_400이고_팔로우_매퍼를_부르지_않는다() throws Exception {
    // Given 정상 회원, 탈퇴한 회원의 남은 Access
    String[] tokens = {access(1, OWN, "OWNER"), access(4, OWN, "OWNER")};

    // When / Then
    for (String token : tokens) {
      for (String companyId : new String[] {"abc", "1.5", "99999999999999999999"}) {
        unfollow(companyId, token)
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.success").value(false))
            .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
      }
    }
    verifyNoInteractions(followMapper);
  }

  // 8 (토큰 없음·잘못된 토큰은 회귀 보호, 탈퇴 회원 확인은 서비스에서 해야 하는 부분)
  @Test
  void 로그인이_없거나_잘못됐거나_탈퇴한_회원이면_모두_401이고_행은_그대로다() throws Exception {
    // Given 회사 20을 팔로우한 탈퇴 회원 4의 남은 Access
    insertFollow(4, TARGET, "2026-12-01 09:00:00");
    String gone = access(4, OWN, "OWNER");

    // When / Then
    unfollow(TARGET, null).andExpect(status().isUnauthorized());
    unfollow(TARGET, "not-a-token").andExpect(status().isUnauthorized());
    unfollow(TARGET, gone)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    assertThat(followCount(4, TARGET)).isEqualTo(1);
  }
}
