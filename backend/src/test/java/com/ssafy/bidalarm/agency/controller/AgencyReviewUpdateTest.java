package com.ssafy.bidalarm.agency.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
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
 * FR-REVIEW-02.3 리뷰 고치기 PUT /api/reviews/{reviewId}. H2. 리뷰는 10:00:00에 쓴 것으로 넣고, 시계는 고칠 때 KST
 * 2026-12-05 10:00:05.700에 둔다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class AgencyReviewUpdateTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String RATING_MSG = "별점은 1~5로 골라 주세요";
  private static final String CONTENT_MSG = "리뷰는 1~1,000자로 입력해 주세요";
  private static final String FORBIDDEN_MSG = "내가 쓴 리뷰만 고칠 수 있어요";
  private static final String NOT_FOUND_MSG = "리뷰를 찾을 수 없어요";
  private static final String WRITTEN_ISO = "2026-12-05T10:00:00+09:00";
  private static final String EDITED_ISO = "2026-12-05T10:00:05+09:00";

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

  private Map<String, Object> body(Object change, Object payment, Object comm, Object content) {
    Map<String, Object> map = new LinkedHashMap<>();
    map.put("ratingChange", change);
    map.put("ratingPayment", payment);
    map.put("ratingCommunication", comm);
    map.put("content", content);
    return map;
  }

  private Map<String, Object> valid() {
    return body(4, 5, 3, "새 글\n둘째 줄");
  }

  private ResultActions edit(String reviewId, Map<String, Object> body, String accessToken)
      throws Exception {
    var request =
        put("/api/reviews/" + reviewId)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(body));
    if (accessToken != null) {
      request.header("Authorization", "Bearer " + accessToken);
    }
    return mockMvc.perform(request);
  }

  private ResultActions edit(long reviewId, Map<String, Object> body, String accessToken)
      throws Exception {
    return edit(String.valueOf(reviewId), body, accessToken);
  }

  private JsonNode data(ResultActions r) throws Exception {
    return objectMapper.readTree(r.andReturn().getResponse().getContentAsString()).path("data");
  }

  private List<String> keys(JsonNode node) {
    List<String> keys = new ArrayList<>();
    node.fieldNames().forEachRemaining(keys::add);
    return keys;
  }

  private Map<String, Object> row(long reviewId) {
    return jdbc.queryForMap("SELECT * FROM agency_review WHERE id = ?", reviewId);
  }

  private LocalDateTime dbTime(String column, long reviewId) {
    return jdbc.queryForObject(
            "SELECT " + column + " FROM agency_review WHERE id = ?", Timestamp.class, reviewId)
        .toLocalDateTime();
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
  void 쓴_회원이_별점과_글을_바꾸면_200과_새_값이고_섞어_보낸_값은_무시하며_다시_봐도_같다() throws Exception {
    // Given 구성원(2)의 리뷰, 다른 리뷰들, 섞어 보낸 기관 코드와 회원 번호
    String token = member2();
    Map<String, Object> otherBefore = row(OTHER);
    Map<String, Object> goneBefore = row(GONE);
    Map<String, Object> request = body(4, 5, 3, "  새 글\n둘째 줄  ");
    request.put("agencyCode", "ZZ");
    request.put("memberId", 3);

    // When
    ResultActions result = edit(TARGET, request, token);

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.reviewId").value(TARGET))
        .andExpect(jsonPath("$.data.ratingChange").value(4))
        .andExpect(jsonPath("$.data.ratingPayment").value(5))
        .andExpect(jsonPath("$.data.ratingCommunication").value(3))
        .andExpect(jsonPath("$.data.content").value("새 글\n둘째 줄"))
        .andExpect(jsonPath("$.data.mine").value(true))
        .andExpect(jsonPath("$.data.author.companyId").value(10))
        .andExpect(jsonPath("$.data.author.companyName").value("가나다건설"))
        .andExpect(jsonPath("$.data.author.withdrawn").value(false))
        .andExpect(jsonPath("$.data.createdAt").value(WRITTEN_ISO))
        .andExpect(jsonPath("$.data.updatedAt").value(EDITED_ISO));
    JsonNode updated = data(result);
    assertThat(keys(updated))
        .containsExactlyInAnyOrder(
            "reviewId",
            "ratingChange",
            "ratingPayment",
            "ratingCommunication",
            "content",
            "author",
            "mine",
            "participation",
            "createdAt",
            "updatedAt");
    JsonNode listed =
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
    JsonNode found = null;
    for (JsonNode item : listed) {
      if (item.path("reviewId").asLong() == TARGET) {
        found = item;
      }
    }
    assertThat(found).isEqualTo(updated);
    Map<String, Object> after = row(TARGET);
    assertThat(after.get("AGENCY_ID")).isEqualTo(agencyA1);
    assertThat(after.get("MEMBER_ID")).isEqualTo(2L);
    assertThat(dbTime("created_at", TARGET)).isEqualTo(LocalDateTime.of(2026, 12, 5, 10, 0, 0));
    assertThat(dbTime("updated_at", TARGET)).isEqualTo(LocalDateTime.of(2026, 12, 5, 10, 0, 5));
    assertThat(row(OTHER)).isEqualTo(otherBefore);
    assertThat(row(GONE)).isEqualTo(goneBefore);
  }

  // 2
  @Test
  void 같은_값으로_다시_보내도_200이고_고친_시각만_바뀐다() throws Exception {
    // Given 지금 저장된 값 그대로
    Map<String, Object> request = body(1, 2, 3, "옛 글");

    // When
    ResultActions result = edit(TARGET, request, member2());

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.content").value("옛 글"))
        .andExpect(jsonPath("$.data.createdAt").value(WRITTEN_ISO))
        .andExpect(jsonPath("$.data.updatedAt").value(EDITED_ISO));
    assertThat(dbTime("created_at", TARGET)).isEqualTo(LocalDateTime.of(2026, 12, 5, 10, 0, 0));
    assertThat(dbTime("updated_at", TARGET)).isEqualTo(LocalDateTime.of(2026, 12, 5, 10, 0, 5));
  }

  private void expectInvalid(Map<String, Object> request, String message) throws Exception {
    Map<String, Object> before = row(TARGET);
    expectError(edit(TARGET, request, member2()), 400, "INVALID_INPUT", message);
    assertThat(row(TARGET)).isEqualTo(before);
  }

  // 3
  @Test
  void 별점_한_칸이_틀리면_400_별점_문구이고_행은_그대로다() throws Exception {
    // Given 틀린 값 6가지를 세 항목에 하나씩
    Object[] wrong = {0, 3.5, "3", 2147483648L, -1, List.of()};
    String[] fields = {"ratingChange", "ratingPayment", "ratingCommunication"};

    for (String field : fields) {
      for (Object value : wrong) {
        Map<String, Object> request = valid();
        request.put(field, value);

        // When / Then
        expectInvalid(request, RATING_MSG);
      }
    }
  }

  // 3
  @Test
  void 글이_1001자이거나_공백뿐이면_400_글_문구이고_행은_그대로다() throws Exception {
    // Given / When / Then
    expectInvalid(body(4, 5, 3, "가".repeat(1001)), CONTENT_MSG);
    expectInvalid(body(4, 5, 3, "   "), CONTENT_MSG);
  }

  // 3
  @Test
  void 별점과_글이_둘_다_틀려도_별점_문구_하나만_준다() throws Exception {
    // Given / When / Then
    expectInvalid(body(0, 5, 3, ""), RATING_MSG);
  }

  // 4
  @Test
  void 남의_리뷰는_다른_회사_같은_회사_구성원_같은_회사_대표_모두_403이고_입력이_틀려도_403이며_행은_그대로다() throws Exception {
    // Given 글쓴이는 구성원(2). 고치는 사람 셋
    String[] tokens = {
      access(3, 20, "OWNER"), access(5, 10, "MEMBER"), access(1, 10, "OWNER"),
    };
    Map<String, Object> before = row(TARGET);

    for (String token : tokens) {
      // When / Then 맞는 입력
      expectError(edit(TARGET, valid(), token), 403, "FORBIDDEN", FORBIDDEN_MSG);
      assertThat(row(TARGET)).isEqualTo(before);
      // 틀린 입력도 400이 아니라 403
      expectError(edit(TARGET, body(0, 6, 3, ""), token), 403, "FORBIDDEN", FORBIDDEN_MSG);
      assertThat(row(TARGET)).isEqualTo(before);
    }
  }

  // 5
  @Test
  void 없는_번호는_0과_음수도_404_REVIEW_NOT_FOUND이다() throws Exception {
    // Given / When / Then
    for (String missing : new String[] {"999", "0", "-1"}) {
      expectError(edit(missing, valid(), member2()), 404, "REVIEW_NOT_FOUND", NOT_FOUND_MSG);
    }
  }

  // 5 (회귀 보호: 껍데기에서도 통과할 수 있음)
  @Test
  void 번호가_숫자가_아니거나_Long을_넘으면_400이다() throws Exception {
    // Given / When / Then
    for (String bad : new String[] {"abc", "9223372036854775808"}) {
      edit(bad, valid(), member2())
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.success").value(false))
          .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
    }
  }

  // 6 (회귀 보호: 껍데기에서도 통과)
  @Test
  void Access가_없으면_401이고_행은_그대로다() throws Exception {
    // Given
    Map<String, Object> before = row(TARGET);

    // When / Then
    edit(TARGET, valid(), null)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    assertThat(row(TARGET)).isEqualTo(before);
  }

  // 6
  @Test
  void 탈퇴한_회원은_자기_리뷰도_입력이_틀려도_401이고_행은_그대로다() throws Exception {
    // Given 회원 4는 INACTIVE, 남은 Access
    String gone = access(4, 10, "OWNER");
    Map<String, Object> before = row(GONE);

    // When / Then
    for (Map<String, Object> request : List.of(valid(), body(0, 6, 3, ""))) {
      edit(GONE, request, gone)
          .andExpect(status().isUnauthorized())
          .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    }
    assertThat(row(GONE)).isEqualTo(before);
  }
}
