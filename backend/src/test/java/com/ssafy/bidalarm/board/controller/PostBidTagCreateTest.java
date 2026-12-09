package com.ssafy.bidalarm.board.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.LinkedHashMap;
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
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** FR-BOARD-03.1 글 쓰기에 공고 붙이기 POST /api/posts (bidNo). H2 + 고정 시계(KST 2026-12-04 12:00:00.700). */
@SpringBootTest
@AutoConfigureMockMvc
class PostBidTagCreateTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String INVALID_MSG = "요청 값이 올바르지 않습니다.";
  private static final String NOT_FOUND_MSG = "공고를 찾을 수 없습니다.";
  private static final String TITLE_LEN_MSG = "제목은 1~100자로 입력해 주세요";
  private static final String BID_OK = "R26BK01736987";
  private static final String BID_CANCELED = "R26BK01766517";
  private static final String BID_CLOSED = "R26BK01774551";

  @TestConfiguration
  static class TestBeans {
    @Bean
    @Primary
    Clock fixedClock() {
      return Clock.fixed(Instant.parse("2026-12-04T03:00:00.700Z"), KST);
    }
  }

  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired JdbcTemplate jdbc;
  @Autowired AccessTokenProvider accessTokenProvider;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    insertMember(1, 10, "owner@member.test", "홍길동", "OWNER", "ACTIVE");
    insertMember(4, 10, "gone@member.test", "김탈퇴", "OWNER", "INACTIVE");
    insertBid(BID_OK, "000", "ACTIVE", "2026-12-20 10:00:00");
    insertBid(BID_CANCELED, "000", "ACTIVE", "2026-12-20 10:00:00");
    insertNotice(BID_CANCELED, "002", "CANCELED", "2026-12-20 10:00:00");
    insertBid(BID_CLOSED, "000", "ACTIVE", "2026-11-30 10:00:00");
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM post");
    jdbc.update("DELETE FROM refresh_token");
    jdbc.update("DELETE FROM member");
    jdbc.update("DELETE FROM company");
    jdbc.update(
        "DELETE FROM bid_notice WHERE bid_no IN (?, ?, ?)", BID_OK, BID_CANCELED, BID_CLOSED);
    jdbc.update("DELETE FROM bid WHERE bid_no IN (?, ?, ?)", BID_OK, BID_CANCELED, BID_CLOSED);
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

  private void insertBid(String bidNo, String ord, String status, String closeAt) {
    jdbc.update("INSERT INTO bid (bid_no, created_at) VALUES (?, '2026-12-01 09:00:00')", bidNo);
    insertNotice(bidNo, ord, status, closeAt);
  }

  private void insertNotice(String bidNo, String ord, String status, String closeAt) {
    jdbc.update(
        "INSERT INTO bid_notice (bid_no, bid_ord, status, title, close_at, raw_json, collected_at)"
            + " VALUES (?, ?, ?, '테스트 공고', ?, '{}', '2026-12-01 09:00:00')",
        bidNo,
        ord,
        status,
        closeAt);
  }

  private String access(long memberId, long companyId, String role) {
    return accessTokenProvider.issue(memberId, companyId, role).token();
  }

  private Map<String, Object> body(String title, boolean withBidNo, Object bidNo) {
    Map<String, Object> map = new LinkedHashMap<>();
    map.put("category", "FREE");
    map.put("title", title);
    map.put("content", "본문");
    if (withBidNo) {
      map.put("bidNo", bidNo);
    }
    return map;
  }

  private Map<String, Object> body(Object bidNo) {
    return body("제목", true, bidNo);
  }

  private ResultActions write(Map<String, Object> body, String accessToken) throws Exception {
    var request =
        post("/api/posts")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(body));
    if (accessToken != null) {
      request.header("Authorization", "Bearer " + accessToken);
    }
    return mockMvc.perform(request);
  }

  private int postCount() {
    return jdbc.queryForObject("SELECT COUNT(*) FROM post", Integer.class);
  }

  private String dbBidNo(long postId) {
    return jdbc.queryForObject("SELECT bid_no FROM post WHERE id = ?", String.class, postId);
  }

  private long created(Map<String, Object> body) throws Exception {
    ResultActions result = write(body, access(1, 10, "OWNER")).andExpect(status().isCreated());
    JsonNode data =
        objectMapper.readTree(result.andReturn().getResponse().getContentAsString()).path("data");
    return data.path("postId").asLong();
  }

  private void expectInvalid(Map<String, Object> body, String message) throws Exception {
    write(body, access(1, 10, "OWNER"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"))
        .andExpect(jsonPath("$.error.message").value(message));
    assertThat(postCount()).isZero();
  }

  private void expectBidNotFound(Map<String, Object> body) throws Exception {
    write(body, access(1, 10, "OWNER"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("BID_NOT_FOUND"));
  }

  // 1
  @Test
  void 있는_공고번호를_붙여_쓰면_201이고_post에_그_공고번호가_저장된다() throws Exception {
    // Given / When
    long postId = created(body(BID_OK));

    // Then
    assertThat(dbBidNo(postId)).isEqualTo(BID_OK);
  }

  // 2
  @Test
  void bidNo_키가_없거나_null이면_201이고_bid_no는_NULL이다() throws Exception {
    // Given 키 없음, null
    Map<String, Object> noKey = body("제목", false, null);
    Map<String, Object> nullValue = body(null);

    for (Map<String, Object> request : new Map[] {noKey, nullValue}) {
      // When
      long postId = created(request);

      // Then
      assertThat(dbBidNo(postId)).isNull();
    }
  }

  // 3
  @Test
  void 앞뒤_공백과_소문자_공고번호는_다듬고_대문자로_맞춰_저장된다() throws Exception {
    // Given " r26bk01736987 " (15자)
    // When
    long postId = created(body(" r26bk01736987 "));

    // Then
    assertThat(dbBidNo(postId)).isEqualTo(BID_OK);
  }

  // 4
  @Test
  void 공고번호가_빈_값_공백뿐_21자면_400_요청_값이_올바르지_않다() throws Exception {
    // Given / When / Then
    for (String bidNo : new String[] {"", "　 ", "A".repeat(21)}) {
      expectInvalid(body(bidNo), INVALID_MSG);
    }
  }

  // 5
  @Test
  void 공고번호_20자는_길이를_통과하고_없는_공고라_404다() throws Exception {
    // Given / When / Then
    expectBidNotFound(body("A".repeat(20)));
  }

  // 6
  @Test
  void 없는_공고번호면_404_BID_NOT_FOUND이고_글은_늘지_않는다() throws Exception {
    // Given / When / Then
    write(body("R26BK99999999"), access(1, 10, "OWNER"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("BID_NOT_FOUND"))
        .andExpect(jsonPath("$.error.message").value(NOT_FOUND_MSG));
    assertThat(postCount()).isZero();
  }

  // 7
  @Test
  void 취소된_공고와_마감이_지난_공고도_붙일_수_있다() throws Exception {
    // Given 최신 차수 CANCELED, close_at이 고정 시계보다 과거
    for (String bidNo : new String[] {BID_CANCELED, BID_CLOSED}) {
      // When
      long postId = created(body(bidNo));

      // Then
      assertThat(dbBidNo(postId)).isEqualTo(bidNo);
    }
  }

  // 8
  @Test
  void 제목이_비고_공고도_없으면_제목_문구가_먼저다() throws Exception {
    // Given / When / Then
    expectInvalid(body("", true, "R26BK99999999"), TITLE_LEN_MSG);
  }

  // 9
  @Test
  void 제목이_비고_공고번호도_빈_값이면_제목_문구가_먼저다() throws Exception {
    // Given / When / Then
    expectInvalid(body("", true, ""), TITLE_LEN_MSG);
  }

  // 10
  @Test
  void 로그인_없음과_탈퇴한_회원은_공고번호와_관계없이_401이고_글은_늘지_않는다() throws Exception {
    // Given / When / Then 로그인 안 함 + 맞는 bidNo
    write(body(BID_OK), null).andExpect(status().isUnauthorized());
    // 탈퇴 회원의 남은 Access + 없는 공고
    write(body("R26BK99999999"), access(4, 10, "OWNER")).andExpect(status().isUnauthorized());
    assertThat(postCount()).isZero();
  }

  // 11
  @Test
  void bid에_없는_번호를_post_bid_no에_직접_넣으면_외래키_오류다() {
    // Given / When / Then
    assertThatThrownBy(
            () ->
                jdbc.update(
                    "INSERT INTO post (member_id, category, title, content, bid_no, created_at,"
                        + " updated_at) VALUES (1, 'FREE', '제목', '본문', 'R26BK99999999',"
                        + " '2026-12-04 12:00:00', '2026-12-04 12:00:00')"))
        .isInstanceOf(DataIntegrityViolationException.class);
  }
}
