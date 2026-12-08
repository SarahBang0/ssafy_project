package com.ssafy.bidalarm.follow.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.follow.mapper.FollowMapper;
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
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DataRetrievalFailureException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * FR-FOLLOW-01.2 회사 팔로우 POST /api/companies/{companyId}/follow. H2 + 고정 시계(KST 2026-12-05
 * 12:00:00.700).
 */
@SpringBootTest
@AutoConfigureMockMvc
class FollowCreateTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final long OWN = 10;
  private static final long TARGET = 20;
  private static final long DORMANT = 30;
  private static final String NOT_FOUND_MSG = "회사를 찾을 수 없어요";
  private static final String OWN_MSG = "내 회사는 팔로우할 수 없어요";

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
  @Autowired SqlSessionTemplate sqlSession;
  @Autowired AccessTokenProvider accessTokenProvider;

  // 8·10번에서 확인·stub한다. 테스트가 끝나면 Spring이 되돌린다.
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

  private ResultActions follow(String companyId, String accessToken) throws Exception {
    var request = post("/api/companies/" + companyId + "/follow");
    if (accessToken != null) {
      request.header("Authorization", "Bearer " + accessToken);
    }
    return mockMvc.perform(request);
  }

  private ResultActions follow(long companyId, String accessToken) throws Exception {
    return follow(String.valueOf(companyId), accessToken);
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

  private void expectError(ResultActions r, int status, String code, String message)
      throws Exception {
    r.andExpect(status().is(status))
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value(code))
        .andExpect(jsonPath("$.error.message").value(message));
  }

  // 1
  @Test
  void 다른_회사를_팔로우하면_200과_팔로잉_응답이고_행이_생기며_시각은_고정_시계의_KST_초다() throws Exception {
    // Given 회사 10의 회원 1, 회사 20(ACTIVE 회원 있음)
    String token = access(1, OWN, "OWNER");

    // When
    ResultActions result = follow(TARGET, token);

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.following").value(true))
        .andExpect(jsonPath("$.data.alreadyFollowing").value(false))
        .andExpect(jsonPath("$.data.followerCount").value(1));
    assertThat(followCount()).isEqualTo(1);
    assertThat(followCount(1, TARGET)).isEqualTo(1);
    Timestamp createdAt =
        jdbc.queryForObject("SELECT created_at FROM follow WHERE member_id = 1", Timestamp.class);
    assertThat(createdAt.toLocalDateTime()).isEqualTo(LocalDateTime.of(2026, 12, 5, 12, 0, 0));
  }

  // 2
  @Test
  void 팔로워_수는_새_팔로우를_포함하고_탈퇴한_회원은_뺀다() throws Exception {
    // Given 회사 20을 ACTIVE 회원 3, INACTIVE 회원 4가 이미 팔로우
    insertFollow(3, TARGET, "2026-12-01 09:00:00");
    insertFollow(4, TARGET, "2026-12-01 10:00:00");

    // When
    ResultActions result = follow(TARGET, access(1, OWN, "OWNER"));

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.data.followerCount").value(2));
  }

  // 01.8-3
  @Test
  void 동료가_이미_팔로우한_회사를_팔로우해도_팔로워_수는_그대로_1이다() throws Exception {
    // Given 회사 10의 동료(회원 6, ACTIVE)가 회사 20을 이미 팔로우
    insertMember(6, OWN, "peer@member.test", "박동료", "MEMBER", "ACTIVE");
    insertFollow(6, TARGET, "2026-12-01 09:00:00");

    // When
    ResultActions result = follow(TARGET, access(1, OWN, "OWNER"));

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.following").value(true))
        .andExpect(jsonPath("$.data.alreadyFollowing").value(false))
        .andExpect(jsonPath("$.data.followerCount").value(1));
  }

  // 3
  @Test
  void 이미_팔로우한_회사를_다시_팔로우하면_이미_팔로우_중이고_행과_시각은_그대로다() throws Exception {
    // Given
    insertFollow(1, TARGET, "2026-12-01 09:00:00");

    // When
    ResultActions result = follow(TARGET, access(1, OWN, "OWNER"));

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.following").value(true))
        .andExpect(jsonPath("$.data.alreadyFollowing").value(true))
        .andExpect(jsonPath("$.data.followerCount").value(1));
    assertThat(followCount()).isEqualTo(1);
    Timestamp createdAt =
        jdbc.queryForObject("SELECT created_at FROM follow WHERE member_id = 1", Timestamp.class);
    assertThat(createdAt.toLocalDateTime()).isEqualTo(LocalDateTime.of(2026, 12, 1, 9, 0, 0));
  }

  // 4
  @Test
  void 팔로우한_회사의_회원이_모두_탈퇴해도_다시_팔로우하면_404가_아니라_200_이미_팔로우_중이다() throws Exception {
    // Given 회사 30은 회원이 모두 INACTIVE인데 회원 1이 이미 팔로우
    insertFollow(1, DORMANT, "2026-12-01 09:00:00");

    // When
    ResultActions result = follow(DORMANT, access(1, OWN, "OWNER"));

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.data.alreadyFollowing").value(true));
    assertThat(followCount()).isEqualTo(1);
  }

  // 5
  @Test
  void 자기_회사를_팔로우하면_400이고_행이_생기지_않는다() throws Exception {
    // When
    ResultActions result = follow(OWN, access(1, OWN, "OWNER"));

    // Then
    expectError(result, 400, "CANNOT_FOLLOW_OWN_COMPANY", OWN_MSG);
    assertThat(followCount()).isZero();
  }

  // 5-b (#753 리뷰 참고 1: 내 회사는 토큰이 아니라 회원 행으로 정한다)
  @Test
  void 토큰의_회사_번호가_회원_행과_달라도_내_회사는_회원_행으로_정해_400이다() throws Exception {
    // Given 회원 1은 DB에서 회사 10인데 토큰에는 회사 20이 적혀 있다
    String stale = access(1, TARGET, "OWNER");

    // When
    ResultActions result = follow(OWN, stale);

    // Then
    expectError(result, 400, "CANNOT_FOLLOW_OWN_COMPANY", OWN_MSG);
    assertThat(followCount()).isZero();
  }

  // 6
  @Test
  void 없는_회사_번호는_0과_음수와_Long_최댓값도_404이고_행이_생기지_않는다() throws Exception {
    // Given
    String token = access(1, OWN, "OWNER");

    // When / Then
    for (String companyId : new String[] {"9999", "0", "-1", "9223372036854775807"}) {
      expectError(follow(companyId, token), 404, "COMPANY_NOT_FOUND", NOT_FOUND_MSG);
    }
    assertThat(followCount()).isZero();
  }

  // 7
  @Test
  void 회원이_모두_탈퇴한_회사를_처음_팔로우하면_404이고_행이_생기지_않는다() throws Exception {
    // When
    ResultActions result = follow(DORMANT, access(1, OWN, "OWNER"));

    // Then
    expectError(result, 404, "COMPANY_NOT_FOUND", NOT_FOUND_MSG);
    assertThat(followCount()).isZero();
  }

  // 8 (회귀 보호: 경로 변수 변환 오류는 기존 예외 처리가 400으로 만든다)
  @Test
  void 번호가_숫자가_아니거나_Long을_넘으면_탈퇴한_회원도_400이고_팔로우_매퍼를_부르지_않는다() throws Exception {
    // Given 정상 회원, 탈퇴한 회원의 남은 Access
    String[] tokens = {access(1, OWN, "OWNER"), access(4, OWN, "OWNER")};

    // When / Then
    for (String token : tokens) {
      for (String companyId : new String[] {"abc", "1.5", "99999999999999999999"}) {
        follow(companyId, token)
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.success").value(false))
            .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
      }
    }
    verifyNoInteractions(followMapper);
    assertThat(followCount()).isZero();
  }

  // 9 (회귀 보호: 401은 기존 보안 필터가 만든다. 탈퇴 회원 확인은 서비스에서 해야 하는 부분)
  @Test
  void 로그인이_없거나_잘못됐거나_탈퇴한_회원이면_모두_401이고_행이_생기지_않는다() throws Exception {
    // Given 탈퇴한 회원(4)의 남은 Access
    String gone = access(4, OWN, "OWNER");

    // When / Then
    follow(TARGET, null).andExpect(status().isUnauthorized());
    follow(TARGET, "not-a-token").andExpect(status().isUnauthorized());
    for (long companyId : new long[] {TARGET, OWN, 0}) {
      follow(companyId, gone)
          .andExpect(status().isUnauthorized())
          .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    }
    assertThat(followCount()).isZero();
  }

  // 10-a
  @Test
  void 넣는_순간_유일_키에_걸리면_200_이미_팔로우_중이다() throws Exception {
    // Given 확인할 때는 없었는데 넣기 직전에 다른 요청이 같은 행을 넣는다 (동시 요청 흉내)
    doAnswer(
            invocation -> {
              sqlSession
                  .getMapper(FollowMapper.class)
                  .insert(
                      invocation.getArgument(0),
                      invocation.getArgument(1),
                      invocation.getArgument(2));
              throw new DuplicateKeyException("uk_follow_member_company");
            })
        .when(followMapper)
        .insert(anyLong(), anyLong(), any());

    // When
    ResultActions result = follow(TARGET, access(1, OWN, "OWNER"));

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.following").value(true))
        .andExpect(jsonPath("$.data.alreadyFollowing").value(true))
        .andExpect(jsonPath("$.data.followerCount").value(1));
    assertThat(followCount()).isEqualTo(1);
  }

  // 10-b
  @Test
  void 넣다가_유일_키가_아닌_DB_오류가_나면_삼키지_않고_500이다() throws Exception {
    // Given
    doThrow(new DataRetrievalFailureException("boom"))
        .when(followMapper)
        .insert(anyLong(), anyLong(), any());

    // When
    ResultActions result = follow(TARGET, access(1, OWN, "OWNER"));

    // Then
    result
        .andExpect(status().isInternalServerError())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INTERNAL_ERROR"));
    assertThat(followCount()).isZero();
  }

  // 10-c (#753 리뷰 참고 1: 유일 키가 아닌 무결성 오류(외래 키 등)도 삼키지 않는다)
  @Test
  void 넣다가_유일_키가_아닌_무결성_오류가_나면_이미_팔로우_중으로_보지_않고_500이다() throws Exception {
    // Given
    doThrow(new DataIntegrityViolationException("fk_follow_company"))
        .when(followMapper)
        .insert(anyLong(), anyLong(), any());

    // When
    ResultActions result = follow(TARGET, access(1, OWN, "OWNER"));

    // Then
    result
        .andExpect(status().isInternalServerError())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INTERNAL_ERROR"));
    assertThat(followCount()).isZero();
  }
}
