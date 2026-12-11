package com.ssafy.bidalarm.agency.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import java.time.Clock;
import java.time.Instant;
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
 * FR-REVIEW-02.1 리뷰 쓰기 POST /api/agencies/{agencyCode}/reviews. H2 + 고정 시계(KST 2026-12-05
 * 10:00:00.123).
 */
@SpringBootTest
@AutoConfigureMockMvc
class AgencyReviewCreateTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String RATING_MSG = "별점은 1~5로 골라 주세요";
  private static final String CONTENT_MSG = "리뷰는 1~1,000자로 입력해 주세요";
  private static final String DUP_MSG = "이 기관에는 이미 리뷰를 썼어요";
  private static final String EMOJI = "😀";
  private static final String NOW_ISO = "2026-12-05T10:00:00+09:00";

  @TestConfiguration
  static class TestBeans {
    @Bean
    @Primary
    Clock fixedClock() {
      return Clock.fixed(Instant.parse("2026-12-05T01:00:00.123Z"), KST);
    }
  }

  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired JdbcTemplate jdbc;
  @Autowired AccessTokenProvider accessTokenProvider;

  long agencyA1;
  long agencyB1;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    jdbc.update("INSERT INTO company (id, name) VALUES (20, '라마바설비')");
    insertMember(1, 10, "owner@member.test", "홍길동", "OWNER", "ACTIVE");
    insertMember(2, 10, "member@member.test", "박둘째", "MEMBER", "ACTIVE");
    insertMember(3, 20, "third@member.test", "최셋째", "OWNER", "ACTIVE");
    insertMember(4, 10, "gone@member.test", "김탈퇴", "OWNER", "INACTIVE");
    jdbc.update("INSERT INTO agency (code, name) VALUES ('A1', '가기관')");
    jdbc.update("INSERT INTO agency (code, name) VALUES ('B1', '나기관')");
    agencyA1 = jdbc.queryForObject("SELECT id FROM agency WHERE code = 'A1'", Long.class);
    agencyB1 = jdbc.queryForObject("SELECT id FROM agency WHERE code = 'B1'", Long.class);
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
            + " VALUES (?, ?, ?, 1, 1, 1, '먼저 쓴 글', '2026-12-01 09:00:00', '2026-12-01 09:00:00')",
        id,
        agencyId,
        memberId);
  }

  private String access(long memberId, long companyId, String role) {
    return accessTokenProvider.issue(memberId, companyId, role).token();
  }

  private String owner() {
    return access(1, 10, "OWNER");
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
    return body(4, 5, 3, "대금은 빨리 줬어요\n소통은 보통");
  }

  private ResultActions write(String agencyCode, Map<String, Object> body, String accessToken)
      throws Exception {
    var request =
        post("/api/agencies/" + agencyCode + "/reviews")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(body));
    if (accessToken != null) {
      request.header("Authorization", "Bearer " + accessToken);
    }
    return mockMvc.perform(request);
  }

  private JsonNode json(ResultActions r) throws Exception {
    return objectMapper.readTree(r.andReturn().getResponse().getContentAsString());
  }

  private List<String> keys(JsonNode node) {
    List<String> keys = new ArrayList<>();
    node.fieldNames().forEachRemaining(keys::add);
    return keys;
  }

  private int reviewCount() {
    return jdbc.queryForObject("SELECT COUNT(*) FROM agency_review", Integer.class);
  }

  private void expectInvalid(Map<String, Object> body, String message) throws Exception {
    write("A1", body, owner())
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"))
        .andExpect(jsonPath("$.error.message").value(message));
    assertThat(reviewCount()).isZero();
  }

  /** 201을 확인하고 DB에 저장된 글을 돌려준 뒤 리뷰 행을 지운다(같은 회원·기관 유일 키 때문에). */
  private String createdContentThenClear(Map<String, Object> body) throws Exception {
    write("A1", body, owner()).andExpect(status().isCreated());
    String saved = jdbc.queryForObject("SELECT content FROM agency_review", String.class);
    jdbc.update("DELETE FROM agency_review");
    return saved;
  }

  // 1
  @Test
  void 구성원이_리뷰를_쓰면_201과_리뷰_하나의_모양이고_요청에_섞인_값은_무시한다() throws Exception {
    // Given 구성원(2, MEMBER)과 섞어 보낸 값
    Map<String, Object> request = valid();
    request.put("reviewId", 999);
    request.put("memberId", 3);
    request.put("createdAt", "2020-01-01T00:00:00+09:00");
    Map<String, Object> fakeAuthor = new LinkedHashMap<>();
    fakeAuthor.put("companyId", 20);
    fakeAuthor.put("companyName", "가짜회사");
    fakeAuthor.put("withdrawn", true);
    request.put("author", fakeAuthor);

    // When
    ResultActions result = write("A1", request, access(2, 10, "MEMBER"));

    // Then
    result
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.ratingChange").value(4))
        .andExpect(jsonPath("$.data.ratingPayment").value(5))
        .andExpect(jsonPath("$.data.ratingCommunication").value(3))
        .andExpect(jsonPath("$.data.content").value("대금은 빨리 줬어요\n소통은 보통"))
        .andExpect(jsonPath("$.data.mine").value(true))
        .andExpect(jsonPath("$.data.author.companyId").value(10))
        .andExpect(jsonPath("$.data.author.companyName").value("가나다건설"))
        .andExpect(jsonPath("$.data.author.withdrawn").value(false))
        .andExpect(jsonPath("$.data.createdAt").value(NOW_ISO))
        .andExpect(jsonPath("$.data.updatedAt").value(NOW_ISO));
    JsonNode data = json(result).path("data");
    assertThat(keys(data))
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
    assertThat(keys(data.path("author")))
        .containsExactlyInAnyOrder("companyId", "companyName", "withdrawn");
    Map<String, Object> row = jdbc.queryForMap("SELECT * FROM agency_review");
    assertThat(data.path("reviewId").asLong()).isNotEqualTo(999L).isEqualTo(row.get("ID"));
    assertThat(row.get("MEMBER_ID")).isEqualTo(2L);
    assertThat(row.get("AGENCY_ID")).isEqualTo(agencyA1);
    assertThat(reviewCount()).isEqualTo(1);
  }

  // 2
  @Test
  void 별점_한_칸이_범위_밖이거나_정수가_아니면_400_별점_문구이고_행은_늘지_않는다() throws Exception {
    // Given 틀린 값 8가지 (빠짐은 키를 뺀다)
    Object absent = new Object();
    Object[] wrong = {0, 6, 3.0, 3.5, "3", true, null, absent};
    String[] fields = {"ratingChange", "ratingPayment", "ratingCommunication"};

    for (String field : fields) {
      for (Object value : wrong) {
        Map<String, Object> request = valid();
        if (value == absent) {
          request.remove(field);
        } else {
          request.put(field, value);
        }

        // When / Then
        expectInvalid(request, RATING_MSG);
      }
    }
  }

  // 3
  @Test
  void 글은_앞뒤_공백을_뺀_1000자와_이모지_1000개까지_통과하고_뺀_글로_저장된다() throws Exception {
    // Given 입력 → 저장될 글
    String thousand = "가".repeat(1000);
    String emojis = EMOJI.repeat(1000);
    String[][] cases = {
      {"  " + thousand + "  ", thousand},
      {"　 " + thousand + " 　", thousand},
      {emojis, emojis},
    };

    for (String[] c : cases) {
      // When / Then
      assertThat(createdContentThenClear(body(4, 5, 3, c[0]))).isEqualTo(c[1]);
    }
  }

  // 3
  @Test
  void 글이_1001자이거나_null_빈값_공백뿐이면_400_글_문구이고_행은_늘지_않는다() throws Exception {
    // Given / When / Then
    expectInvalid(body(4, 5, 3, "가".repeat(1001)), CONTENT_MSG);
    expectInvalid(body(4, 5, 3, null), CONTENT_MSG);
    expectInvalid(body(4, 5, 3, ""), CONTENT_MSG);
    expectInvalid(body(4, 5, 3, "   "), CONTENT_MSG);
    expectInvalid(body(4, 5, 3, "　　 \n\t　"), CONTENT_MSG);
  }

  // 3
  @Test
  void 글_가운데_줄바꿈은_그대로_저장된다() throws Exception {
    // Given / When / Then
    assertThat(createdContentThenClear(body(4, 5, 3, "첫 줄\n\n둘째 줄\r\n셋째 줄")))
        .isEqualTo("첫 줄\n\n둘째 줄\r\n셋째 줄");
  }

  // 4
  @Test
  void 별점_두_칸과_글이_함께_틀려도_별점_문구_하나만_준다() throws Exception {
    // Given / When / Then
    expectInvalid(body(0, 6, 3, ""), RATING_MSG);
  }

  // 5
  @Test
  void 이미_쓴_회원이_다시_쓰면_입력이_틀려도_409이고_기존_번호를_주며_행은_그대로다() throws Exception {
    // Given 회원 1이 A1에 이미 리뷰 55를 썼다
    insertReview(55, agencyA1, 1);

    // When / Then 맞는 입력과 틀린 입력 모두
    for (Map<String, Object> request : List.of(valid(), body(0, 6, 3, ""))) {
      write("A1", request, owner())
          .andExpect(status().isConflict())
          .andExpect(jsonPath("$.success").value(false))
          .andExpect(jsonPath("$.error.code").value("REVIEW_ALREADY_EXISTS"))
          .andExpect(jsonPath("$.error.message").value(DUP_MSG))
          .andExpect(jsonPath("$.error.details.reviewId").value(55));
    }
    assertThat(reviewCount()).isEqualTo(1);
  }

  // 7
  @Test
  void 같은_회원은_다른_기관에_쓰고_같은_회사의_다른_회원은_같은_기관에_쓸_수_있다() throws Exception {
    // Given 회원 1이 A1에 이미 썼다
    insertReview(55, agencyA1, 1);

    // When / Then 회원 1이 B1에, 같은 회사 회원 2가 A1에
    write("B1", valid(), owner()).andExpect(status().isCreated());
    write("A1", valid(), access(2, 10, "MEMBER")).andExpect(status().isCreated());
    assertThat(reviewCount()).isEqualTo(3);
    assertThat(agencyB1).isNotEqualTo(agencyA1);
  }

  // 8
  @Test
  void 없는_기관이면_입력이_틀려도_404_AGENCY_NOT_FOUND이고_행은_늘지_않는다() throws Exception {
    // Given / When / Then 맞는 입력과 틀린 입력 모두
    for (Map<String, Object> request : List.of(valid(), body(0, 6, 3, ""))) {
      write("ZZ", request, owner())
          .andExpect(status().isNotFound())
          .andExpect(jsonPath("$.error.code").value("AGENCY_NOT_FOUND"));
    }
    assertThat(reviewCount()).isZero();
  }

  // 8 (#767 리뷰: MySQL utf8mb4_bin은 PAD SPACE라 뒤 공백을 빼고 비교한다. H2는 원래 구분해서 회귀 보호, MySQL은 손으로 확인)
  @Test
  void 코드_뒤에_공백이_붙으면_같은_기관이_아니라_404이고_행은_늘지_않는다() throws Exception {
    // Given 기관 A1 / When 코드 뒤에 공백 하나 (%20)
    mockMvc
        .perform(
            post("/api/agencies/{agencyCode}/reviews", "A1 ")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(valid()))
                .header("Authorization", "Bearer " + owner()))
        // Then
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error.code").value("AGENCY_NOT_FOUND"));
    assertThat(reviewCount()).isZero();
  }

  // 9 (회귀 보호: 껍데기에서도 통과)
  @Test
  void Access가_없으면_입력이_틀려도_401이고_행은_늘지_않는다() throws Exception {
    // Given / When / Then
    write("A1", valid(), null).andExpect(status().isUnauthorized());
    write("A1", body(0, 6, 3, ""), null)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    assertThat(reviewCount()).isZero();
  }

  // 9
  @Test
  void 탈퇴한_회원의_남은_Access는_입력이_틀려도_401이고_행은_늘지_않는다() throws Exception {
    // Given 회원 4는 INACTIVE
    String gone = access(4, 10, "OWNER");

    // When / Then
    write("A1", valid(), gone).andExpect(status().isUnauthorized());
    write("A1", body(0, 6, 3, ""), gone)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    assertThat(reviewCount()).isZero();
  }

  // 10
  @Test
  void 충돌_409에는_details가_있고_입력_400에는_details_키가_없다() throws Exception {
    // Given 회원 1이 A1에 이미 썼다
    insertReview(55, agencyA1, 1);

    // When
    ResultActions conflict = write("A1", valid(), owner());
    ResultActions invalid = write("B1", body(0, 6, 3, ""), owner());

    // Then
    conflict.andExpect(status().isConflict());
    assertThat(json(conflict).path("error").has("details")).isTrue();
    invalid.andExpect(status().isBadRequest());
    assertThat(json(invalid).path("error").has("details")).isFalse();
  }
}
