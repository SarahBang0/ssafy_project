package com.ssafy.bidalarm.bid.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** FR-BID-08.1 최근 본 공고 기록 POST /api/members/me/recent-bids/{bidNo}. H2 + 바꿀 수 있는 고정 시계(KST). */
@SpringBootTest
@AutoConfigureMockMvc
class RecentBidRecordTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String X = "R26BK00000001";
  private static final String Y = "R26BK00000002";
  private static final String Z = "R26BK00000003";
  private static final String W = "R26BK00000004";
  private static final String BID = "R26BK01736987";

  /** 테스트마다 시각을 바꿀 수 있는 고정 시계. */
  static class SettableClock extends Clock {
    private final AtomicReference<Instant> now =
        new AtomicReference<>(Instant.parse("2026-12-21T01:00:00.789Z"));

    void set(String kstLocal) {
      now.set(java.time.LocalDateTime.parse(kstLocal).atZone(KST).toInstant());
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
      return now.get();
    }
  }

  @TestConfiguration
  static class TestBeans {
    @Bean
    @Primary
    SettableClock settableClock() {
      return new SettableClock();
    }
  }

  @Autowired MockMvc mockMvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired AccessTokenProvider accessTokenProvider;
  @Autowired SettableClock clock;

  @BeforeEach
  void setUp() {
    clean();
    clock.set("2026-12-21T10:00:00.789");
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    insertMember(1, "m1@member.test");
    insertMember(2, "m2@member.test");
    for (String bidNo : new String[] {X, Y, Z, W, BID}) {
      insertBid(bidNo, "000", "ACTIVE", "2026-12-30 18:00:00");
    }
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM recent_bid");
    jdbc.update("DELETE FROM refresh_token");
    jdbc.update("DELETE FROM member");
    jdbc.update("DELETE FROM company");
    jdbc.update("DELETE FROM bid_notice");
    jdbc.update("DELETE FROM bid");
  }

  private void insertMember(long id, String email) {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (?, 10, ?, 'x', '회원', 'MEMBER', 'ACTIVE')",
        id,
        email);
  }

  private void insertBid(String bidNo, String ord, String status, String closeAt) {
    jdbc.update(
        "INSERT INTO bid (bid_no) SELECT ? WHERE NOT EXISTS (SELECT 1 FROM bid WHERE bid_no = ?)",
        bidNo,
        bidNo);
    jdbc.update(
        "INSERT INTO bid_notice (bid_no, bid_ord, status, notice_kind, title,"
            + " demand_agency_code, demand_agency_name, noticed_at, close_at, raw_json,"
            + " collected_at) VALUES (?, ?, ?, '일반공고', ?, 'A1', '가기관', '2026-12-01 09:00:00',"
            + " ?, '{}', '2026-12-20 10:00:00')",
        bidNo,
        ord,
        status,
        "제목 " + bidNo + "-" + ord,
        closeAt);
  }

  private void insertRecent(long memberId, String bidNo, String viewedAt) {
    jdbc.update(
        "INSERT INTO recent_bid (member_id, bid_no, viewed_at) VALUES (?, ?, ?)",
        memberId,
        bidNo,
        viewedAt);
  }

  private String access(long memberId) {
    return accessTokenProvider.issue(memberId, 10, "MEMBER").token();
  }

  private ResultActions record(String bidNo, String accessToken) throws Exception {
    var request = post(java.net.URI.create("/api/members/me/recent-bids/" + bidNo));
    if (accessToken != null) {
      request.header("Authorization", "Bearer " + accessToken);
    }
    return mockMvc.perform(request);
  }

  /** 회원의 줄을 id 순으로 "공고번호 시각" 문자열로 돌려준다. */
  private List<String> rows(long memberId) {
    return jdbc.query(
        "SELECT bid_no, viewed_at FROM recent_bid WHERE member_id = ? ORDER BY id",
        (rs, i) -> rs.getString(1) + " " + rs.getTimestamp(2).toLocalDateTime(),
        memberId);
  }

  private int totalRows() {
    return jdbc.queryForObject("SELECT COUNT(*) FROM recent_bid", Integer.class);
  }

  private void giveThreeRows() {
    insertRecent(1, X, "2026-12-21 10:00:00");
    insertRecent(1, Y, "2026-12-21 10:01:00");
    insertRecent(1, Z, "2026-12-21 10:02:00");
  }

  // 1
  @Test
  void 처음_보는_공고를_기록하면_200_data_null이고_줄_하나가_초_단위_KST_시각으로_생긴다() throws Exception {
    // Given 회원 1의 줄 0개, 시계 10:00:00.789
    // When
    ResultActions result = record(BID, access(1));

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data").doesNotExist());
    assertThat(rows(1)).containsExactly(BID + " 2026-12-21T10:00");
    assertThat(totalRows()).isEqualTo(1);
  }

  // 2
  @Test
  void 같은_공고를_정리되는_번호로_다시_기록하면_줄은_늘지_않고_시각만_바뀐다() throws Exception {
    // Given
    insertRecent(1, BID, "2026-12-21 10:00:00");
    clock.set("2026-12-21T10:05:00");

    // When 소문자·공백이 섞인 번호
    ResultActions result = record("%20" + BID.toLowerCase() + "%20", access(1));

    // Then
    result.andExpect(status().isOk());
    assertThat(rows(1)).containsExactly(BID + " 2026-12-21T10:05");
  }

  // 3
  @Test
  void 줄이_두_개일_때_세_번째를_기록하면_지우는_줄_없이_세_개가_된다() throws Exception {
    // Given
    insertRecent(1, X, "2026-12-21 10:00:00");
    insertRecent(1, Y, "2026-12-21 10:01:00");
    clock.set("2026-12-21T10:02:00");

    // When
    record(Z, access(1)).andExpect(status().isOk());

    // Then
    assertThat(rows(1))
        .containsExactly(X + " 2026-12-21T10:00", Y + " 2026-12-21T10:01", Z + " 2026-12-21T10:02");
  }

  // 4
  @Test
  void 줄이_세_개일_때_네_번째를_기록하면_가장_오래된_줄이_지워진다() throws Exception {
    // Given
    giveThreeRows();
    clock.set("2026-12-21T10:03:00");

    // When
    record(W, access(1)).andExpect(status().isOk());

    // Then
    assertThat(rows(1))
        .containsExactly(Y + " 2026-12-21T10:01", Z + " 2026-12-21T10:02", W + " 2026-12-21T10:03");
  }

  // 5
  @Test
  void 줄이_세_개일_때_그중_하나를_다시_기록하면_세_줄_그대로이고_그_줄_시각만_바뀐다() throws Exception {
    // Given
    giveThreeRows();
    clock.set("2026-12-21T10:03:00");

    // When
    record(Y, access(1)).andExpect(status().isOk());

    // Then
    assertThat(rows(1))
        .containsExactly(X + " 2026-12-21T10:00", Y + " 2026-12-21T10:03", Z + " 2026-12-21T10:02");
  }

  // 6
  @Test
  void 시각이_모두_같으면_id가_가장_작은_줄이_지워진다() throws Exception {
    // Given X<Y<Z 순으로 id, 시각은 모두 10:00
    insertRecent(1, X, "2026-12-21 10:00:00");
    insertRecent(1, Y, "2026-12-21 10:00:00");
    insertRecent(1, Z, "2026-12-21 10:00:00");
    clock.set("2026-12-21T10:00:00");

    // When
    record(W, access(1)).andExpect(status().isOk());

    // Then
    assertThat(rows(1))
        .containsExactly(Y + " 2026-12-21T10:00", Z + " 2026-12-21T10:00", W + " 2026-12-21T10:00");
  }

  // 7
  @Test
  void 다른_회원의_줄은_세지도_지우지도_않는다() throws Exception {
    // Given 회원 1·2 모두 X·Y·Z
    giveThreeRows();
    insertRecent(2, X, "2026-12-21 10:00:00");
    insertRecent(2, Y, "2026-12-21 10:01:00");
    insertRecent(2, Z, "2026-12-21 10:02:00");
    clock.set("2026-12-21T10:03:00");

    // When
    record(W, access(1)).andExpect(status().isOk());

    // Then
    assertThat(rows(2))
        .containsExactly(X + " 2026-12-21T10:00", Y + " 2026-12-21T10:01", Z + " 2026-12-21T10:02");
  }

  // 8 (회귀 보호 성격: 껍데기가 예외를 던져도 500이라 400은 통과하지 않는다. 줄이 그대로인 검증만 껍데기로 통과 가능)
  @ParameterizedTest
  @ValueSource(strings = {"%20%20%20", "R26BK0000000000000001"})
  void 공백뿐이거나_21자_번호면_400이고_기존_세_줄은_그대로다(String bidNo) throws Exception {
    // Given
    giveThreeRows();

    // When
    ResultActions result = record(bidNo, access(1));

    // Then
    result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
    assertThat(rows(1)).hasSize(3);
  }

  // 9
  @Test
  void 없는_공고를_기록하면_404이고_기존_세_줄은_그대로다() throws Exception {
    // Given
    giveThreeRows();

    // When
    ResultActions result = record("R26BK99999999", access(1));

    // Then
    result
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error.code").value("BID_NOT_FOUND"));
    assertThat(rows(1))
        .containsExactly(X + " 2026-12-21T10:00", Y + " 2026-12-21T10:01", Z + " 2026-12-21T10:02");
  }

  // 10-a
  @Test
  void 마감이_지난_공고도_기록된다() throws Exception {
    // Given 마감이 시계(12/21)보다 이전인 공고
    insertBid("R26BK00000010", "000", "ACTIVE", "2026-12-01 18:00:00");

    // When
    ResultActions result = record("R26BK00000010", access(1));

    // Then
    result.andExpect(status().isOk());
    assertThat(rows(1)).containsExactly("R26BK00000010 2026-12-21T10:00");
  }

  // 10-b
  @Test
  void 최신_차수가_취소된_공고도_기록된다() throws Exception {
    // Given 000은 ACTIVE, 001이 CANCELED
    insertBid("R26BK00000011", "000", "ACTIVE", "2026-12-30 18:00:00");
    insertBid("R26BK00000011", "001", "CANCELED", "2026-12-30 18:00:00");

    // When
    ResultActions result = record("R26BK00000011", access(1));

    // Then
    result.andExpect(status().isOk());
    assertThat(rows(1)).containsExactly("R26BK00000011 2026-12-21T10:00");
  }

  // 11 (껍데기로도 통과 가능: 401은 기존 보안 필터가 만든다)
  @Test
  void 토큰이_없으면_401이고_줄이_생기지_않는다() throws Exception {
    // When
    ResultActions result = record(BID, null);

    // Then
    result
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    assertThat(totalRows()).isZero();
  }

  // 11 (껍데기로도 통과 가능)
  @Test
  void 잘못된_Access면_401이고_줄이_생기지_않는다() throws Exception {
    // When
    ResultActions result = record(BID, "not-a-token");

    // Then
    result
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    assertThat(totalRows()).isZero();
  }
}
