package com.ssafy.bidalarm.agency.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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

/** FR-REVIEW-06.3 전체 리뷰 목록 기관명 검색(q)·별점 낮은순(rating_asc). H2 + 고정 시계. */
@SpringBootTest
@AutoConfigureMockMvc
class ReviewListSearchTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");

  @TestConfiguration
  static class TestBeans {
    @Bean
    @Primary
    Clock fixedClock() {
      return Clock.fixed(Instant.parse("2026-12-05T01:00:00Z"), KST);
    }
  }

  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired JdbcTemplate jdbc;

  long seoul;
  long gyeonggi;
  long pps;
  long abc;

  @BeforeEach
  void setUp() {
    clean();
    for (long i = 1; i <= 4; i++) {
      jdbc.update("INSERT INTO company (id, name) VALUES (?, ?)", i * 10, "회사" + i);
      jdbc.update(
          "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
              + " VALUES (?, ?, ?, 'x', ?, 'OWNER', 'ACTIVE')",
          i,
          i * 10,
          "m" + i + "@member.test",
          "회원" + i);
    }
    seoul = insertAgency("S1", "서울특별시교육청");
    gyeonggi = insertAgency("G1", "경기도교육청");
    pps = insertAgency("P1", "조달청");
    abc = insertAgency("X1", "ABC공단");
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

  private long insertAgency(String code, String name) {
    jdbc.update("INSERT INTO agency (code, name) VALUES (?, ?)", code, name);
    return jdbc.queryForObject("SELECT id FROM agency WHERE code = ?", Long.class, code);
  }

  private void insertReview(long id, long agencyId, long memberId, int rating, String createdAt) {
    jdbc.update(
        "INSERT INTO agency_review (id, agency_id, member_id, rating_change, rating_payment,"
            + " rating_communication, content, created_at, updated_at)"
            + " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
        id,
        agencyId,
        memberId,
        rating,
        rating,
        rating,
        "글" + id,
        createdAt,
        createdAt);
  }

  /** 네 기관에 리뷰 하나씩: 101 서울교육청, 102 경기교육청, 103 조달청, 104 ABC공단. */
  private void seedFour() {
    insertReview(101, seoul, 1, 3, "2026-12-01 09:00:00");
    insertReview(102, gyeonggi, 2, 3, "2026-12-02 09:00:00");
    insertReview(103, pps, 3, 3, "2026-12-03 09:00:00");
    insertReview(104, abc, 4, 3, "2026-12-04 09:00:00");
  }

  private ResultActions list(String... params) throws Exception {
    MockHttpServletRequestBuilder request = get("/api/reviews");
    for (int i = 0; i < params.length; i += 2) {
      request.param(params[i], params[i + 1]);
    }
    return mockMvc.perform(request);
  }

  private JsonNode json(ResultActions r) throws Exception {
    return objectMapper.readTree(r.andReturn().getResponse().getContentAsString());
  }

  private List<Long> reviewIds(JsonNode body) {
    List<Long> ids = new ArrayList<>();
    body.path("data").path("items").forEach(item -> ids.add(item.path("reviewId").asLong()));
    return ids;
  }

  private long totalCount(JsonNode body) {
    return body.path("data").path("totalCount").asLong();
  }

  // 1
  @Test
  void 기관명에_교육청이_들어간_리뷰만_나오고_totalCount도_그_수다() throws Exception {
    seedFour();

    JsonNode body = json(list("q", "교육청").andExpect(status().isOk()));

    assertThat(reviewIds(body)).containsExactly(102L, 101L);
    assertThat(totalCount(body)).isEqualTo(2);
  }

  // 2
  @Test
  void 영문_소문자_abc로_찾아도_ABC공단_리뷰가_나온다() throws Exception {
    seedFour();

    JsonNode body = json(list("q", "abc").andExpect(status().isOk()));

    assertThat(reviewIds(body)).containsExactly(104L);
    assertThat(totalCount(body)).isEqualTo(1);
  }

  // 3
  @Test
  void 앞_공백과_뒤_전각_공백이_붙은_검색어는_공백을_뺀_검색어와_같다() throws Exception {
    seedFour();

    JsonNode body = json(list("q", "  교육청\u3000").andExpect(status().isOk()));

    assertThat(reviewIds(body)).containsExactly(102L, 101L);
    assertThat(totalCount(body)).isEqualTo(2);
  }

  // 3
  @Test
  void 공백만_있는_검색어는_거르지_않고_전체가_나온다() throws Exception {
    seedFour();

    JsonNode body = json(list("q", "   ").andExpect(status().isOk()));

    assertThat(reviewIds(body)).containsExactly(104L, 103L, 102L, 101L);
    assertThat(totalCount(body)).isEqualTo(4);
  }

  // 4
  @Test
  void 검색어가_100자면_200이다() throws Exception {
    seedFour();
    String q = "가".repeat(100);
    assertThat(q.codePointCount(0, q.length())).isEqualTo(100);

    list("q", q).andExpect(status().isOk());
  }

  // 4
  @Test
  void 검색어가_101자면_400_INVALID_INPUT이다() throws Exception {
    seedFour();
    String q = "가".repeat(101);
    assertThat(q.codePointCount(0, q.length())).isEqualTo(101);

    list("q", q)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }

  // 5
  @Test
  void 검색어가_퍼센트면_글자_그대로_찾아서_0건이다() throws Exception {
    seedFour();

    JsonNode body = json(list("q", "%").andExpect(status().isOk()));

    assertThat(reviewIds(body)).isEmpty();
    assertThat(totalCount(body)).isZero();
  }

  // 5 (#1154 리뷰 참고 1): 밑줄도 글자 그대로라 한 글자 아무거나와 맞지 않는다
  @Test
  void 검색어가_밑줄이면_글자_그대로_찾아서_0건이다() throws Exception {
    seedFour();

    JsonNode body = json(list("q", "_").andExpect(status().isOk()));

    assertThat(reviewIds(body)).isEmpty();
    assertThat(totalCount(body)).isZero();
  }

  // 5 (#1154 리뷰 참고 1·재리뷰 참고 1): 이스케이프 글자 느낌표도 글자 그대로 찾는다.
  // 기관명에 「!」가 든 리뷰를 넣어야 느낌표 이스케이프가 빠졌을 때(「%!%」가 「끝이 %」로 읽혀 0건) 실패한다
  @Test
  void 검색어가_느낌표면_이름에_느낌표가_든_기관_리뷰만_나온다() throws Exception {
    seedFour();
    long bang = insertAgency("B1", "느낌표!공단");
    insertReview(105, bang, 1, 3, "2026-12-04 10:00:00");

    JsonNode body = json(list("q", "!").andExpect(status().isOk()));

    assertThat(reviewIds(body)).containsExactly(105L);
    assertThat(totalCount(body)).isEqualTo(1);
  }

  // 4 (#1154 리뷰 참고 1): 길이는 코드포인트로 센다. 이모지 100개는 UTF-16으로 200칸이어도 100자다
  @Test
  void 검색어가_이모지_100개면_200이다() throws Exception {
    seedFour();
    String q = "😀".repeat(100);
    assertThat(q.codePointCount(0, q.length())).isEqualTo(100);
    assertThat(q.length()).isEqualTo(200);

    list("q", q).andExpect(status().isOk());
  }

  // 6
  @Test
  void 별점_낮은순은_합이_같으면_나중에_쓴_글이_먼저고_합이_큰_글이_마지막이다() throws Exception {
    insertReview(101, seoul, 1, 1, "2026-12-03 09:00:00"); // 합 3, 나중
    insertReview(102, gyeonggi, 2, 1, "2026-12-01 09:00:00"); // 합 3, 먼저
    insertReview(103, pps, 3, 5, "2026-12-02 09:00:00"); // 합 15

    JsonNode body = json(list("sort", "rating_asc").andExpect(status().isOk()));

    assertThat(reviewIds(body)).containsExactly(101L, 102L, 103L);
  }

  // 7
  @Test
  void 정렬_값이_대문자_RATING_ASC면_400이다() throws Exception {
    seedFour();

    list("sort", "RATING_ASC")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }

  // 7
  @Test
  void 정렬_값이_rating_desc면_400이다() throws Exception {
    seedFour();

    list("sort", "rating_desc")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }

  // 8 (회귀 보호)
  @Test
  void 기관별_목록은_rating_asc를_여전히_400으로_막는다() throws Exception {
    seedFour();

    mockMvc
        .perform(get("/api/agencies/S1/reviews").param("sort", "rating_asc"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }

  // 9
  @Test
  void 검색과_낮은순과_쪽_크기_1이면_1쪽에는_별점_합이_가장_낮은_리뷰가_나온다() throws Exception {
    insertReview(101, seoul, 1, 4, "2026-12-01 09:00:00");
    insertReview(102, gyeonggi, 2, 2, "2026-12-02 09:00:00");
    insertReview(103, pps, 3, 1, "2026-12-03 09:00:00");

    JsonNode body =
        json(
            list("q", "교육청", "sort", "rating_asc", "size", "1", "page", "1")
                .andExpect(status().isOk()));

    assertThat(reviewIds(body)).containsExactly(102L);
    assertThat(totalCount(body)).isEqualTo(2);
  }

  // 9
  @Test
  void 검색과_낮은순과_쪽_크기_1이면_2쪽에는_그_다음_리뷰가_나온다() throws Exception {
    insertReview(101, seoul, 1, 4, "2026-12-01 09:00:00");
    insertReview(102, gyeonggi, 2, 2, "2026-12-02 09:00:00");
    insertReview(103, pps, 3, 1, "2026-12-03 09:00:00");

    JsonNode body =
        json(
            list("q", "교육청", "sort", "rating_asc", "size", "1", "page", "2")
                .andExpect(status().isOk()));

    assertThat(reviewIds(body)).containsExactly(101L);
    assertThat(totalCount(body)).isEqualTo(2);
  }

  // 9
  @Test
  void 검색_결과_범위_밖_쪽은_빈_목록이고_totalCount는_거른_건수다() throws Exception {
    insertReview(101, seoul, 1, 4, "2026-12-01 09:00:00");
    insertReview(102, gyeonggi, 2, 2, "2026-12-02 09:00:00");
    insertReview(103, pps, 3, 1, "2026-12-03 09:00:00");

    JsonNode body =
        json(list("q", "교육청", "sort", "rating_asc", "page", "99").andExpect(status().isOk()));

    assertThat(reviewIds(body)).isEmpty();
    assertThat(totalCount(body)).isEqualTo(2);
  }

  // 10
  @Test
  void 맞는_기관이_없으면_200_빈_목록이고_totalCount는_0이다() throws Exception {
    seedFour();

    JsonNode body = json(list("q", "없는기관").andExpect(status().isOk()));

    assertThat(reviewIds(body)).isEmpty();
    assertThat(totalCount(body)).isZero();
  }
}
