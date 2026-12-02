package com.ssafy.bidalarm.watch.controller;

import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.fasterxml.jackson.databind.JsonNode;
import com.ssafy.bidalarm.watch.mapper.WatchMapper;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.mockito.ArgumentCaptor;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * FR-WATCH-01.3 홈·검색 카드 {@code watched} 테스트 공통 바탕. 회사·회원은 {@link WatchApiTestBase}의 것(9001 김철수·이영희,
 * 9002 박민수)을 쓰고, 카드가 될 공고는 {@link #insertCard}로 넣는다. 시계는 KST 2026-12-03 10:00 고정.
 *
 * <p>찜 조회 횟수는 {@link WatchMapper#findWatchedBidNos}를 spy로 감싸 센다.
 */
abstract class WatchedCardTestBase extends WatchApiTestBase {

  /** 카드 공고 A·B와 제목 접두사. 검색 테스트는 이 접두사를 keyword로 쓴다. */
  static final String CARD_A = "R26BK00000021";

  static final String CARD_B = "R26BK00000022";
  static final String CARD_TITLE_KEYWORD = "찜카드테스트";

  /** 이 테스트들이 넣는 수집 기록의 range_end. 다른 기록보다 늦어서 collectedAt이 된다. */
  static final String COLLECTED_END = "2099-01-01 09:00:00";

  @MockitoSpyBean WatchMapper watchMapper;

  @BeforeEach
  void seedCards() {
    cleanCards();
  }

  @AfterEach
  void tearDownCards() {
    cleanCards();
  }

  private void cleanCards() {
    jdbc.update("DELETE FROM watch WHERE bid_no IN (?, ?)", CARD_A, CARD_B);
    jdbc.update("DELETE FROM bid_notice WHERE bid_no IN (?, ?)", CARD_A, CARD_B);
    jdbc.update("DELETE FROM bid WHERE bid_no IN (?, ?)", CARD_A, CARD_B);
    jdbc.update("DELETE FROM collect_log WHERE range_end = ?", COLLECTED_END);
  }

  /**
   * 카드가 될 공고 한 건(차수 000, ACTIVE)을 넣는다. noticedAt·closeAt은 "2026-12-03 08:00:00" 꼴이고 null이면 없음. 홈
   * 「오늘 올라온」은 noticedAt이 오늘(KST)이고 마감 전, 「마감 임박」은 마감이 지금~D-3.
   */
  void insertCard(String bidNo, String noticedAt, String closeAt) {
    jdbc.update("INSERT INTO bid (bid_no) VALUES (?)", bidNo);
    jdbc.update(
        "INSERT INTO bid_notice (bid_no, bid_ord, status, notice_kind, title, noticed_at, close_at,"
            + " raw_json, collected_at) VALUES (?, '000', 'ACTIVE', '일반공고', ?, ?, ?, '{}',"
            + " '2026-11-28 10:00:00')",
        bidNo,
        CARD_TITLE_KEYWORD + " " + bidNo,
        noticedAt,
        closeAt);
  }

  /** 마지막 수집 성공 기록(range_end = {@link #COLLECTED_END})을 넣는다. */
  void insertCollectLog() {
    jdbc.update(
        "INSERT INTO collect_log (job_type, status, range_start, range_end, started_at)"
            + " VALUES ('BID', 'SUCCESS', '2098-12-31 09:00:00', ?, '2099-01-01 09:00:00')",
        COLLECTED_END);
  }

  // ───────── 요청 ─────────

  /** 홈 GET. authorization이 null이면 헤더 없음. */
  ResultActions getHome(String authorization) throws Exception {
    MockHttpServletRequestBuilder request = get("/api/home");
    if (authorization != null) {
      request.header("Authorization", authorization);
    }
    return mockMvc.perform(request);
  }

  /** 검색 GET (keyword = {@link #CARD_TITLE_KEYWORD}). authorization이 null이면 헤더 없음. */
  ResultActions searchCards(String authorization) throws Exception {
    MockHttpServletRequestBuilder request = get("/api/bids").param("keyword", CARD_TITLE_KEYWORD);
    if (authorization != null) {
      request.header("Authorization", authorization);
    }
    return mockMvc.perform(request);
  }

  // ───────── 응답 읽기 ─────────

  /** 홈 구역("closingSoon"·"today")의 카드를 공고번호 → watched로 돌려준다. */
  Map<String, Boolean> homeWatched(ResultActions result, String section) throws Exception {
    return watchedByBidNo(body(result).path("data").path(section).path("items"));
  }

  /** 검색 결과 카드를 공고번호 → watched로 돌려준다. */
  Map<String, Boolean> searchWatched(ResultActions result) throws Exception {
    return watchedByBidNo(body(result).path("data").path("items"));
  }

  JsonNode body(ResultActions result) throws Exception {
    return objectMapper.readTree(result.andReturn().getResponse().getContentAsString());
  }

  private static Map<String, Boolean> watchedByBidNo(JsonNode items) {
    Map<String, Boolean> watched = new LinkedHashMap<>();
    items.forEach(
        item -> watched.put(item.path("bidNoticeNo").asText(), item.path("watched").asBoolean()));
    return watched;
  }

  // ───────── 찜 조회 횟수 ─────────

  void verifyWatchLookupNever() {
    verify(watchMapper, never()).findWatchedBidNos(anyLong(), anyCollection());
  }

  /** 찜 조회가 정확히 한 번이었음을 확인하고, 그때 넘긴 회사 번호와 공고번호 목록을 돌려준다. */
  Lookup verifyWatchLookupOnce() {
    ArgumentCaptor<Collection<String>> bidNos = ArgumentCaptor.captor();
    ArgumentCaptor<Long> companyId = ArgumentCaptor.forClass(Long.class);
    verify(watchMapper, times(1)).findWatchedBidNos(companyId.capture(), bidNos.capture());
    return new Lookup(companyId.getValue(), bidNos.getValue());
  }

  record Lookup(long companyId, Collection<String> bidNos) {}
}
