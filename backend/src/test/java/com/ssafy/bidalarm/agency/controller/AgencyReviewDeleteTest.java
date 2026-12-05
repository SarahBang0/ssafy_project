package com.ssafy.bidalarm.agency.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.agency.mapper.AgencyReviewMapper;
import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * FR-REVIEW-02.4 리뷰 지우기 DELETE /api/reviews/{reviewId}. H2. 리뷰는 10:00:00에 쓴 것으로 넣고, 시계는 KST
 * 2026-12-05 10:00:05.700에 둔다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class AgencyReviewDeleteTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String FORBIDDEN_MSG = "내가 쓴 리뷰만 지울 수 있어요";
  private static final String NOT_FOUND_MSG = "리뷰를 찾을 수 없어요";

  /** 구성원(2)이 A1에 쓴 리뷰. */
  private static final long TARGET = 100;

  /** 다른 회사 회원(3)이 A1에 쓴 리뷰. */
  private static final long OTHER = 200;

  /** 탈퇴한 회원(4)이 A1에 쓴 리뷰. */
  private static final long GONE = 300;

  /** 테스트가 시각을 옮길 수 있는 시계. */
  static final class MutableClock extends Clock {
    private volatile Instant instant = Instant.parse("2026-12-05T01:00:00Z");

    void set(Instant next) {
      this.instant = next;
    }

    @Override
    public ZoneId getZone() {
      return KST;
    }

    @Override
    public Clock withZone(ZoneId zone) {
      return this;
    }

    @Override
    public Instant instant() {
      return instant;
    }
  }

  @TestConfiguration
  static class TestBeans {
    @Bean
    @Primary
    MutableClock mutableClock() {
      return new MutableClock();
    }
  }

  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired JdbcTemplate jdbc;
  @Autowired AgencyReviewMapper agencyReviewMapper;
  @Autowired MutableClock clock;
  @Autowired AccessTokenProvider accessTokenProvider;

  long agencyA1;

  @BeforeEach
  void setUp() {
    clean();
    clock.set(Instant.parse("2026-12-05T01:00:05.700Z"));
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    jdbc.update("INSERT INTO company (id, name) VALUES (20, '라마바설비')");
    insertMember(1, 10, "owner@member.test", "홍길동", "OWNER", "ACTIVE");
    insertMember(2, 10, "member@member.test", "박둘째", "MEMBER", "ACTIVE");
    insertMember(3, 20, "third@member.test", "최셋째", "OWNER", "ACTIVE");
    insertMember(4, 10, "gone@member.test", "김탈퇴", "OWNER", "INACTIVE");
    insertMember(5, 10, "fifth@member.test", "정다섯", "MEMBER", "ACTIVE");
    jdbc.update("INSERT INTO agency (code, name) VALUES ('A1', '가기관')");
    agencyA1 = jdbc.queryForObject("SELECT id FROM agency WHERE code = 'A1'", Long.class);
    insertReview(TARGET, agencyA1, 2);
    insertReview(OTHER, agencyA1, 3);
    insertReview(GONE, agencyA1, 4);
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM agency_review");
    jdbc.update("DELETE FROM agency");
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

  private void insertReview(long id, long agencyId, long memberId) {
    jdbc.update(
        "INSERT INTO agency_review (id, agency_id, member_id, rating_change, rating_payment,"
            + " rating_communication, content, created_at, updated_at)"
            + " VALUES (?, ?, ?, 1, 2, 3, '옛 글', '2026-12-05 10:00:00', '2026-12-05 10:00:00')",
        id,
        agencyId,
        memberId);
  }

  private String access(long memberId, long companyId, String role) {
    return accessTokenProvider.issue(memberId, companyId, role).token();
  }

  private String member2() {
    return access(2, 10, "MEMBER");
  }

  private ResultActions remove(String reviewId, String accessToken) throws Exception {
    var request = delete("/api/reviews/" + reviewId);
    if (accessToken != null) {
      request.header("Authorization", "Bearer " + accessToken);
    }
    return mockMvc.perform(request);
  }

  private ResultActions remove(long reviewId, String accessToken) throws Exception {
    return remove(String.valueOf(reviewId), accessToken);
  }

  private ResultActions write(String agencyCode, String accessToken) throws Exception {
    return mockMvc.perform(
        post("/api/agencies/" + agencyCode + "/reviews")
            .contentType(MediaType.APPLICATION_JSON)
            .content(
                "{\"ratingChange\":4,\"ratingPayment\":5,\"ratingCommunication\":3,"
                    + "\"content\":\"다시 쓴 글\"}")
            .header("Authorization", "Bearer " + accessToken));
  }

  private Map<String, Object> row(long reviewId) {
    return jdbc.queryForMap("SELECT * FROM agency_review WHERE id = ?", reviewId);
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
  void 쓴_회원이_자기_리뷰를_지우면_200_data_null이고_목록에서_빠지며_다른_리뷰는_그대로고_다시_지우면_404다() throws Exception {
    // Given 구성원(2)의 리뷰와 다른 회사 회원(3)의 리뷰가 같은 기관에 있다
    String token = member2();
    Map<String, Object> otherBefore = row(OTHER);

    // When
    ResultActions result = remove(TARGET, token);

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true));
    JsonNode response =
        objectMapper.readTree(result.andReturn().getResponse().getContentAsString());
    assertThat(response.path("data").isNull()).isTrue();
    JsonNode items =
        objectMapper
            .readTree(
                mockMvc
                    .perform(
                        get("/api/agencies/A1/reviews").header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andReturn()
                    .getResponse()
                    .getContentAsString())
            .path("data")
            .path("items");
    List<Long> ids = new ArrayList<>();
    for (JsonNode item : items) {
      ids.add(item.path("reviewId").asLong());
    }
    assertThat(ids).doesNotContain(TARGET).contains(OTHER);
    assertThat(
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM agency_review WHERE id = ?", Integer.class, TARGET))
        .isZero();
    assertThat(row(OTHER)).isEqualTo(otherBefore);
    expectError(remove(TARGET, token), 404, "REVIEW_NOT_FOUND", NOT_FOUND_MSG);
  }

  // 2
  @Test
  void 지운_회원이_같은_기관에_다시_쓰면_201이다() throws Exception {
    // Given 구성원(2)이 자기 리뷰를 지웠다
    String token = member2();
    remove(TARGET, token).andExpect(status().isOk());

    // When
    ResultActions result = write("A1", token);

    // Then
    result.andExpect(status().isCreated()).andExpect(jsonPath("$.success").value(true));
  }

  // 3
  @Test
  void 남의_리뷰는_다른_회사_같은_회사_구성원_같은_회사_대표_모두_403이고_행은_그대로다() throws Exception {
    // Given 글쓴이는 구성원(2). 지우는 사람 셋
    String[] tokens = {
      access(3, 20, "OWNER"), access(5, 10, "MEMBER"), access(1, 10, "OWNER"),
    };
    Map<String, Object> before = row(TARGET);

    for (String token : tokens) {
      // When / Then
      expectError(remove(TARGET, token), 403, "FORBIDDEN", FORBIDDEN_MSG);
      assertThat(row(TARGET)).isEqualTo(before);
    }
  }

  // 4
  @Test
  void 없는_번호는_0과_음수도_404_REVIEW_NOT_FOUND이다() throws Exception {
    // Given / When / Then
    for (String missing : new String[] {"999", "0", "-1"}) {
      expectError(remove(missing, member2()), 404, "REVIEW_NOT_FOUND", NOT_FOUND_MSG);
    }
  }

  // 4 (회귀 보호: 껍데기에서도 통과할 수 있음)
  @Test
  void 번호가_숫자가_아니면_400이다() throws Exception {
    // Given / When / Then
    remove("abc", member2())
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }

  // 5 (회귀 보호: 껍데기에서도 통과)
  @Test
  void Access가_없으면_401이고_행은_그대로다() throws Exception {
    // Given
    Map<String, Object> before = row(TARGET);

    // When / Then
    remove(TARGET, null)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    assertThat(row(TARGET)).isEqualTo(before);
  }

  // 5
  @Test
  void 탈퇴한_회원은_자기_리뷰도_401이고_행은_그대로다() throws Exception {
    // Given 회원 4는 INACTIVE, 남은 Access
    String gone = access(4, 10, "OWNER");
    Map<String, Object> before = row(GONE);

    // When / Then
    remove(GONE, gone)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    assertThat(row(GONE)).isEqualTo(before);
  }

  // #770 리뷰 참고 1: 서비스의 403 확인을 거치지 않고 매퍼를 다른 회원 번호로 불러도 지워지지 않는다
  @Test
  void 매퍼를_쓴_회원이_아닌_번호로_부르면_지운_행이_0이고_리뷰는_남는다() {
    // When
    int deleted = agencyReviewMapper.delete(TARGET, 3L);

    // Then
    assertThat(deleted).isZero();
    assertThat(
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM agency_review WHERE id = ?", Long.class, TARGET))
        .isEqualTo(1L);
  }
}
