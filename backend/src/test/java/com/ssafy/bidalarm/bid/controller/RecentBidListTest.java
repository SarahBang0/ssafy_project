package com.ssafy.bidalarm.bid.controller;

import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import com.ssafy.bidalarm.watch.mapper.WatchMapper;
import java.time.Clock;
import java.time.LocalDateTime;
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

/** FR-BID-08.2 최근 본 공고 목록 GET /api/members/me/recent-bids. H2 + 고정 시계(2026-12-21 10:10 KST). */
@SpringBootTest
@AutoConfigureMockMvc
class RecentBidListTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String X = "R26BK00000001";
  private static final String Y = "R26BK00000002";
  private static final String Z = "R26BK00000003";
  private static final String W = "R26BK00000004";

  @TestConfiguration
  static class TestBeans {
    @Bean
    @Primary
    Clock fixedClock() {
      return Clock.fixed(LocalDateTime.parse("2026-12-21T10:10:00").atZone(KST).toInstant(), KST);
    }
  }

  @Autowired MockMvc mockMvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired AccessTokenProvider accessTokenProvider;

  @MockitoSpyBean WatchMapper watchMapper;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    insertMember(1, "m1@member.test");
    insertMember(2, "m2@member.test");
    for (String bidNo : new String[] {X, Y, Z, W}) {
      insertBid(bidNo, "000", "ACTIVE", "2026-12-30 18:00:00");
    }
    jdbc.update(
        "INSERT INTO collect_log (job_type, range_start, range_end, status, started_at)"
            + " VALUES ('BID', '2026-12-21 08:00:00', '2026-12-21 09:00:00', 'SUCCESS',"
            + " '2026-12-21 09:00:00')");
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM collect_log");
    jdbc.update("DELETE FROM watch");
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

  private void insertWatch(long companyId, String bidNo) {
    jdbc.update(
        "INSERT INTO watch (company_id, bid_no, status, created_by, updated_by)"
            + " VALUES (?, ?, 'NOTICE', 1, 1)",
        companyId,
        bidNo);
  }

  private void giveThreeRows() {
    insertRecent(1, X, "2026-12-21 10:00:00");
    insertRecent(1, Y, "2026-12-21 10:01:00");
    insertRecent(1, Z, "2026-12-21 10:02:00");
  }

  private String access(long memberId) {
    return accessTokenProvider.issue(memberId, 10, "MEMBER").token();
  }

  private ResultActions list(String accessToken) throws Exception {
    var request = get("/api/members/me/recent-bids");
    if (accessToken != null) {
      request.header("Authorization", "Bearer " + accessToken);
    }
    return mockMvc.perform(request);
  }

  // 1
  @Test
  void 세_개를_본_회원의_목록은_최근_본_순이고_수집_기준시각이_KST_형식이다() throws Exception {
    // Given
    giveThreeRows();

    // When
    ResultActions result = list(access(1));

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.items", hasSize(3)))
        .andExpect(jsonPath("$.data.items[0].bid.bidNoticeNo").value(Z))
        .andExpect(jsonPath("$.data.items[1].bid.bidNoticeNo").value(Y))
        .andExpect(jsonPath("$.data.items[2].bid.bidNoticeNo").value(X))
        .andExpect(jsonPath("$.data.collectedAt", startsWith("2026-12-21T09:00:00")))
        .andExpect(jsonPath("$.data.collectedAt", endsWith("+09:00")));
  }

  // 2
  @Test
  void 줄이_네_개여도_가장_최근_세_개만_나온다() throws Exception {
    // Given 직접 넣은 4번째 줄 W(10:03)
    giveThreeRows();
    insertRecent(1, W, "2026-12-21 10:03:00");

    // When
    ResultActions result = list(access(1));

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items", hasSize(3)))
        .andExpect(jsonPath("$.data.items[0].bid.bidNoticeNo").value(W))
        .andExpect(jsonPath("$.data.items[1].bid.bidNoticeNo").value(Z))
        .andExpect(jsonPath("$.data.items[2].bid.bidNoticeNo").value(Y));
  }

  // 3
  @Test
  void 차수가_여러_개인_공고는_최신_차수_값으로_카드가_만들어진다() throws Exception {
    // Given X의 000·001 (001은 마감이 다름)
    insertBid(X, "001", "ACTIVE", "2026-12-31 18:00:00");
    insertRecent(1, X, "2026-12-21 10:00:00");

    // When
    ResultActions result = list(access(1));

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items", hasSize(1)))
        .andExpect(jsonPath("$.data.items[0].bid.bidNoticeOrd").value("001"))
        .andExpect(jsonPath("$.data.items[0].bid.title").value("제목 " + X + "-001"))
        .andExpect(jsonPath("$.data.items[0].bid.closeAt", startsWith("2026-12-31T18:00:00")));
  }

  // 4
  @Test
  void 회사가_찜한_공고만_watched_true이고_찜_조회는_한_번이다() throws Exception {
    // Given 회사 10이 Y 찜
    giveThreeRows();
    insertWatch(10, Y);

    // When
    ResultActions result = list(access(1));

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items[0].bid.bidNoticeNo").value(Z))
        .andExpect(jsonPath("$.data.items[0].bid.watched").value(false))
        .andExpect(jsonPath("$.data.items[1].bid.bidNoticeNo").value(Y))
        .andExpect(jsonPath("$.data.items[1].bid.watched").value(true))
        .andExpect(jsonPath("$.data.items[2].bid.watched").value(false));
    verify(watchMapper, times(1)).findWatchedBidNos(anyLong(), any());
  }

  // 5
  @Test
  void 본_공고가_없으면_빈_목록이고_찜_조회는_하지_않는다() throws Exception {
    // Given 줄 0개

    // When
    ResultActions result = list(access(1));

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.items", hasSize(0)));
    verify(watchMapper, never()).findWatchedBidNos(anyLong(), any());
  }

  // 6
  @Test
  void 다른_회원이_본_공고는_내_목록에_나오지_않는다() throws Exception {
    // Given 회원 2만 X를 봄
    insertRecent(2, X, "2026-12-21 10:00:00");

    // When
    ResultActions result = list(access(1));

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.data.items", hasSize(0)));
  }

  // 7
  @Test
  void 마감_지난_공고와_취소된_공고와_정상_공고는_closed_canceled가_각각_다르다() throws Exception {
    // Given 마감 지남(X) · 최신 차수 CANCELED(Y) · 정상(Z)
    jdbc.update("DELETE FROM bid_notice WHERE bid_no = ?", X);
    insertBid(X, "000", "ACTIVE", "2026-12-01 18:00:00");
    insertBid(Y, "001", "CANCELED", "2026-12-30 18:00:00");
    insertRecent(1, X, "2026-12-21 10:00:00");
    insertRecent(1, Y, "2026-12-21 10:01:00");
    insertRecent(1, Z, "2026-12-21 10:02:00");

    // When
    ResultActions result = list(access(1));

    // Then Z, Y, X 순
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items[0].closed").value(false))
        .andExpect(jsonPath("$.data.items[0].canceled").value(false))
        .andExpect(jsonPath("$.data.items[1].closed").value(false))
        .andExpect(jsonPath("$.data.items[1].canceled").value(true))
        .andExpect(jsonPath("$.data.items[2].closed").value(true))
        .andExpect(jsonPath("$.data.items[2].canceled").value(false));
  }

  // 8
  @Test
  void 공고_행이_없는_줄은_빠지고_나머지만_나온다() throws Exception {
    // Given Y의 공고 행이 없다
    giveThreeRows();
    jdbc.update("DELETE FROM bid_notice WHERE bid_no = ?", Y);
    jdbc.update("DELETE FROM bid WHERE bid_no = ?", Y);

    // When
    ResultActions result = list(access(1));

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items", hasSize(2)))
        .andExpect(jsonPath("$.data.items[0].bid.bidNoticeNo").value(Z))
        .andExpect(jsonPath("$.data.items[1].bid.bidNoticeNo").value(X));
  }

  // 9 (회귀 보호: 401은 기존 보안 필터가 만든다)
  @Test
  void 토큰이_없으면_401이다() throws Exception {
    list(null)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
  }

  // 9 (회귀 보호)
  @Test
  void 잘못된_Access면_401이다() throws Exception {
    list("not-a-token")
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
  }
}
