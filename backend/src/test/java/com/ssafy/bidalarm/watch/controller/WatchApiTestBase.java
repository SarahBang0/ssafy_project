package com.ssafy.bidalarm.watch.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * FR-WATCH-01.1 공고 찜·해제 API 테스트 공통 바탕. H2에 회사·회원·공고를 직접 넣고(D-49), 실제 Access를 발급해 호출한다.
 *
 * <p>회사 9001(김철수 OWNER 9101·이영희 MEMBER 9102), 9002(박민수 OWNER 9201). 찜은 시드하지 않는다. 트랜잭션 없이 실제로 커밋하므로
 * 매번 시작과 끝에 이 클래스가 넣은 행만 지운다.
 *
 * <p>시계는 {@link #NOW} (2026-12-03T01:00:00Z, UTC 영역 = KST 10:00)로 고정한다. 토큰 발급·검증도 같은 {@code Clock}
 * 빈을 쓰므로 고정 시각 기준으로 일관된다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(WatchApiTestBase.FixedClockConfig.class)
public abstract class WatchApiTestBase {

  /** 모든 watch 테스트의 현재 시각. KST로는 2026-12-03 10:00:00. */
  static final Instant NOW = Instant.parse("2026-12-03T01:00:00Z");

  /**
   * 고정 instant를 돌려주고, watch 서비스 쪽(테스트 클래스 제외)에서 {@code instant()}를 읽은 횟수를 센다. 토큰 발급·검증 등 다른 곳의 읽기는
   * 세지 않는다. {@code withZone}으로 만든 시계도 같은 카운터를 쓴다.
   */
  static final class CountingClock extends Clock {
    private static final String WATCH_PACKAGE = "com.ssafy.bidalarm.watch.";

    private final Instant instant;
    private final ZoneId zone;
    private final AtomicInteger watchReads;

    CountingClock(Instant instant, ZoneId zone, AtomicInteger watchReads) {
      this.instant = instant;
      this.zone = zone;
      this.watchReads = watchReads;
    }

    @Override
    public ZoneId getZone() {
      return zone;
    }

    @Override
    public Clock withZone(ZoneId newZone) {
      return new CountingClock(instant, newZone, watchReads);
    }

    @Override
    public Instant instant() {
      if (calledFromWatchCode()) {
        watchReads.incrementAndGet();
      }
      return instant;
    }

    private static boolean calledFromWatchCode() {
      return StackWalker.getInstance()
          .walk(
              frames ->
                  frames.anyMatch(
                      f ->
                          f.getClassName().startsWith(WATCH_PACKAGE)
                              && !f.getClassName().contains("Test")));
    }

    int watchReads() {
      return watchReads.get();
    }

    void reset() {
      watchReads.set(0);
    }
  }

  @TestConfiguration
  static class FixedClockConfig {
    @Bean
    @Primary
    CountingClock watchTestClock() {
      return new CountingClock(NOW, ZoneOffset.UTC, new AtomicInteger());
    }
  }

  protected static final long COMPANY_A = 9001L;
  protected static final long COMPANY_B = 9002L;
  protected static final long KIM = 9101L; // 김철수, 9001 OWNER
  protected static final long LEE = 9102L; // 이영희, 9001 MEMBER
  protected static final long PARK = 9201L; // 박민수, 9002 OWNER

  /** 차수 000·정정 001이 있는 공고. */
  protected static final String MAIN = "R26BK01736987";

  /** 마감이 지난 공고. */
  protected static final String CLOSED = "R26BK00000001";

  /** 최신 차수가 취소공고인 공고. */
  protected static final String CANCELED = "R26BK00000002";

  /** 번호가 정확히 20자인 공고. */
  static final String LEN20 = "R26BK00000000000TEST";

  /**
   * {@code bid} 행만 있고 {@code bid_notice}는 없는 공고 (데이터 이상, FR-WATCH-03.1). {@link
   * #insertBidWithoutNotice()}로 넣는다.
   */
  protected static final String NO_NOTICE = "R26BK00000003";

  /** 형식은 맞지만 DB에 없는 번호. */
  static final String ABSENT = "R26BK99999999";

  /** 사전규격 번호. */
  protected static final String PRE_SPEC = "R26BD00271700";

  /** 본공고가 연결된(bid_notice_nos 있음) 사전규격. {@link #insertPreSpec}로 넣는다 (FR-WATCH-01.2). */
  static final String PRE_SPEC_LINKED = "R26BD00271701";

  /** 의견 등록 마감이 지난 사전규격. {@link #insertPreSpec}로 넣는다 (FR-WATCH-01.2). */
  static final String PRE_SPEC_PAST = "R26BD00271702";

  /** 형식은 맞지만 DB에 없는 사전규격 번호. */
  static final String PRE_SPEC_ABSENT = "R26BD99999999";

  /** 테스트마다 {@link #insertExtraBid}로 마감·차수를 정해 넣는 공고 (FR-WATCH-03.2). */
  static final String EXTRA = "R26BK00000011";

  /** 목록 테스트용 사전규격 번호 접두사 (FR-WATCH-03.4). {@link #listPreSpecNo}. {@link #clean}이 이 접두사로 지운다. */
  private static final String LIST_PRE_SPEC_PREFIX = "R26BD000002";

  /** 마감이 다른 공고를 여럿 넣는 정렬·페이지 테스트용 번호 수 (FR-WATCH-03.3). {@link #sortBidNo}. */
  private static final int SORT_BID_COUNT = 30;

  private static final String ALL_BID_NOS =
      "'"
          + String.join(
              "','",
              Stream.concat(
                      Stream.of(MAIN, CLOSED, CANCELED, LEN20, NO_NOTICE, EXTRA),
                      IntStream.rangeClosed(1, SORT_BID_COUNT)
                          .mapToObj(WatchApiTestBase::sortBidNo))
                  .toList())
          + "'";

  @Autowired protected MockMvc mockMvc;
  @Autowired protected ObjectMapper objectMapper;
  @Autowired protected JdbcTemplate jdbc;
  @Autowired AccessTokenProvider accessTokenProvider;
  @Autowired CountingClock clock;

  @BeforeEach
  void seed() {
    clock.reset();
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (?, '가나다건설')", COMPANY_A);
    jdbc.update("INSERT INTO company (id, name) VALUES (?, '라마바설비')", COMPANY_B);
    insertMember(KIM, COMPANY_A, "watch-kim@a.com", "김철수", "OWNER");
    insertMember(LEE, COMPANY_A, "watch-lee@a.com", "이영희", "MEMBER");
    insertMember(PARK, COMPANY_B, "watch-park@b.com", "박민수", "OWNER");

    insertBid(MAIN);
    insertNotice(MAIN, "000", "ACTIVE", "일반공고", "2026-12-20 10:00:00");
    insertNotice(MAIN, "001", "ACTIVE", "변경공고", "2026-12-21 10:00:00");
    insertBid(CLOSED);
    insertNotice(CLOSED, "000", "ACTIVE", "일반공고", "2020-01-01 10:00:00");
    insertBid(CANCELED);
    insertNotice(CANCELED, "000", "ACTIVE", "일반공고", "2026-12-20 10:00:00");
    insertNotice(CANCELED, "001", "CANCELED", "취소공고", "2026-12-20 10:00:00");
    insertBid(LEN20);
    insertNotice(LEN20, "000", "ACTIVE", "일반공고", "2026-12-20 10:00:00");
    jdbc.update(
        "INSERT INTO pre_spec (pre_spec_no, title, raw_json, collected_at)"
            + " VALUES (?, '사전규격 제목', '{}', '2026-11-28 10:00:00')",
        PRE_SPEC);
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update(
        "DELETE FROM plan_checklist_item WHERE watch_id IN"
            + " (SELECT id FROM watch WHERE company_id IN (?, ?))",
        COMPANY_A,
        COMPANY_B);
    jdbc.update("DELETE FROM watch WHERE company_id IN (?, ?)", COMPANY_A, COMPANY_B);
    jdbc.update("DELETE FROM bid_notice WHERE bid_no IN (" + ALL_BID_NOS + ")");
    jdbc.update("DELETE FROM bid WHERE bid_no IN (" + ALL_BID_NOS + ")");
    jdbc.update(
        "DELETE FROM pre_spec WHERE pre_spec_no IN (?, ?, ?)",
        PRE_SPEC,
        PRE_SPEC_LINKED,
        PRE_SPEC_PAST);
    jdbc.update("DELETE FROM pre_spec WHERE pre_spec_no LIKE ?", LIST_PRE_SPEC_PREFIX + "%");
    jdbc.update("DELETE FROM member WHERE id IN (?, ?, ?)", KIM, LEE, PARK);
    jdbc.update("DELETE FROM company WHERE id IN (?, ?)", COMPANY_A, COMPANY_B);
  }

  private void insertMember(long id, long companyId, String email, String name, String role) {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (?, ?, ?, 'unused-hash', ?, ?, 'ACTIVE')",
        id,
        companyId,
        email,
        name,
        role);
  }

  private void insertBid(String bidNo) {
    jdbc.update("INSERT INTO bid (bid_no) VALUES (?)", bidNo);
  }

  private void insertNotice(String bidNo, String ord, String status, String kind, String closeAt) {
    jdbc.update(
        "INSERT INTO bid_notice (bid_no, bid_ord, status, notice_kind, title, close_at, raw_json,"
            + " collected_at) VALUES (?, ?, ?, ?, ?, ?, '{}', '2026-11-28 10:00:00')",
        bidNo,
        ord,
        status,
        kind,
        "제목 " + bidNo + "-" + ord,
        closeAt);
  }

  // ───────── 인증·요청 ─────────

  /** Authorization 헤더 값 (Bearer + 실제 Access). */
  String bearer(long memberId, long companyId, String role) {
    return "Bearer " + accessTokenProvider.issue(memberId, companyId, role).token();
  }

  protected String 김철수() {
    return bearer(KIM, COMPANY_A, "OWNER");
  }

  protected String 이영희() {
    return bearer(LEE, COMPANY_A, "MEMBER");
  }

  String 박민수() {
    return bearer(PARK, COMPANY_B, "OWNER");
  }

  /** 경로 값은 템플릿 변수로 넘겨 URL 인코딩된다 (공백·전각 공백 포함). authorization이 null이면 헤더 없음. */
  ResultActions postWatch(String authorization, String bidNo) throws Exception {
    MockHttpServletRequestBuilder request = post("/api/watches/{bidNo}", bidNo);
    if (authorization != null) {
      request.header("Authorization", authorization);
    }
    return mockMvc.perform(request);
  }

  ResultActions deleteWatch(String authorization, String bidNo) throws Exception {
    MockHttpServletRequestBuilder request = delete("/api/watches/{bidNo}", bidNo);
    if (authorization != null) {
      request.header("Authorization", authorization);
    }
    return mockMvc.perform(request);
  }

  /** 사전규격 찜 POST (FR-WATCH-01.2). authorization이 null이면 헤더 없음. 경로 값은 템플릿 변수로 넘겨 URL 인코딩된다. */
  ResultActions postPreSpecWatch(String authorization, String preSpecNo) throws Exception {
    MockHttpServletRequestBuilder request = post("/api/watches/pre-specs/{preSpecNo}", preSpecNo);
    if (authorization != null) {
      request.header("Authorization", authorization);
    }
    return mockMvc.perform(request);
  }

  ResultActions deletePreSpecWatch(String authorization, String preSpecNo) throws Exception {
    MockHttpServletRequestBuilder request = delete("/api/watches/pre-specs/{preSpecNo}", preSpecNo);
    if (authorization != null) {
      request.header("Authorization", authorization);
    }
    return mockMvc.perform(request);
  }

  /**
   * 공고 찜 메모 PATCH (FR-WATCH-02.1). body가 null이면 본문·Content-Type 없음. authorization이 null이면 헤더 없음. 경로
   * 값은 템플릿 변수로 넘긴다.
   */
  ResultActions patchBidMemo(String authorization, String bidNo, String body) throws Exception {
    return sendMemo(patch("/api/watches/{bidNo}/memo", bidNo), authorization, body);
  }

  ResultActions patchPreSpecMemo(String authorization, String preSpecNo, String body)
      throws Exception {
    return sendMemo(
        patch("/api/watches/pre-specs/{preSpecNo}/memo", preSpecNo), authorization, body);
  }

  private ResultActions sendMemo(
      MockHttpServletRequestBuilder request, String authorization, String body) throws Exception {
    if (authorization != null) {
      request.header("Authorization", authorization);
    }
    if (body != null) {
      request.contentType(MediaType.APPLICATION_JSON).content(body);
    }
    return mockMvc.perform(request);
  }

  /** 내 찜 목록 GET (FR-WATCH-03.1). authorization이 null이면 헤더 없음. */
  ResultActions getWatches(String authorization) throws Exception {
    MockHttpServletRequestBuilder request = get("/api/watches");
    if (authorization != null) {
      request.header("Authorization", authorization);
    }
    return mockMvc.perform(request);
  }

  /** 쿼리 파라미터(이름·값 쌍)를 붙인 내 찜 목록 GET (FR-WATCH-03.3). authorization이 null이면 헤더 없음. */
  ResultActions getWatchesWithQuery(String authorization, String... nameValuePairs)
      throws Exception {
    MockHttpServletRequestBuilder request = get("/api/watches");
    for (int i = 0; i < nameValuePairs.length; i += 2) {
      request.param(nameValuePairs[i], nameValuePairs[i + 1]);
    }
    if (authorization != null) {
      request.header("Authorization", authorization);
    }
    return mockMvc.perform(request);
  }

  /**
   * {@link #EXTRA} 공고에 차수 한 개를 넣는다 (처음이면 {@code bid} 행도). closeAt은 "2026-12-03 10:00:00" 꼴이고 null이면
   * 마감 없음.
   */
  void insertExtraBid(String ord, String status, String closeAt) {
    Integer exists =
        jdbc.queryForObject("SELECT COUNT(*) FROM bid WHERE bid_no = ?", Integer.class, EXTRA);
    if (exists == 0) {
      insertBid(EXTRA);
    }
    insertNotice(EXTRA, ord, status, "CANCELED".equals(status) ? "취소공고" : "일반공고", closeAt);
  }

  /** 정렬·페이지 테스트용 공고 번호. n은 1~{@value #SORT_BID_COUNT}. */
  protected static String sortBidNo(int n) {
    return String.format("R26BK%08d", 100 + n);
  }

  /** 사전규격 목록 테스트용 사전규격 번호 (FR-WATCH-03.4). n은 1~99. 13자. */
  protected static String listPreSpecNo(int n) {
    return String.format("R26BD%08d", 200 + n);
  }

  /** 목록 응답 items의 공고번호를 나온 순서대로 돌려준다. */
  List<String> itemBidNos(ResultActions result) throws Exception {
    JsonNode items =
        objectMapper
            .readTree(result.andReturn().getResponse().getContentAsString())
            .path("data")
            .path("items");
    List<String> bidNos = new ArrayList<>();
    items.forEach(item -> bidNos.add(item.path("bid").path("bidNoticeNo").asText()));
    return bidNos;
  }

  /** {@link #sortBidNo}(n) 공고에 차수 000 하나를 넣는다. closeAt은 "2026-12-03 10:00:00" 꼴이고 null이면 마감 없음. */
  protected void insertSortBid(int n, String status, String closeAt) {
    insertBid(sortBidNo(n));
    insertNotice(sortBidNo(n), "000", status, "CANCELED".equals(status) ? "취소공고" : "일반공고", closeAt);
  }

  /** ACTIVE 공고를 넣고 김철수 회사(9001)가 찜한 행의 watch.id를 돌려준다. */
  protected long insertSortBidWatch(int n, String closeAt) {
    insertSortBid(n, "ACTIVE", closeAt);
    return insertBidWatch(COMPANY_A, sortBidNo(n), KIM);
  }

  /** {@link #NO_NOTICE} 공고의 {@code bid} 행만 넣는다 (차수 없음). */
  protected void insertBidWithoutNotice() {
    insertBid(NO_NOTICE);
  }

  // ───────── 시드·조회 (watch) ─────────

  /** 공고 찜 한 행을 넣고 id를 돌려준다. stage 기본 NOTICE. */
  protected long insertBidWatch(long companyId, String bidNo, long memberId) {
    return insertBidWatch(companyId, bidNo, memberId, "NOTICE", null, null);
  }

  protected long insertBidWatch(
      long companyId, String bidNo, long memberId, String status, String gaveUpAt, String memo) {
    jdbc.update(
        "INSERT INTO watch (company_id, bid_no, status, gave_up_at, memo, created_by, updated_by,"
            + " created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, '2026-11-30 09:00:00',"
            + " '2026-11-30 09:00:00')",
        companyId,
        bidNo,
        status,
        gaveUpAt,
        memo,
        memberId,
        memberId);
    return jdbc.queryForObject(
        "SELECT id FROM watch WHERE company_id = ? AND bid_no = ?", Long.class, companyId, bidNo);
  }

  /** 사전규격 찜 한 행(bid_no NULL)을 넣고 id를 돌려준다. */
  protected long insertPreSpecWatch(long companyId, String preSpecNo, long memberId) {
    return insertPreSpecWatch(companyId, preSpecNo, memberId, null);
  }

  long insertPreSpecWatch(long companyId, String preSpecNo, long memberId, String memo) {
    jdbc.update(
        "INSERT INTO watch (company_id, pre_spec_no, status, memo, created_by, updated_by,"
            + " created_at, updated_at) VALUES (?, ?, 'PRE_SPEC', ?, ?, ?, '2026-11-30 09:00:00',"
            + " '2026-11-30 09:00:00')",
        companyId,
        preSpecNo,
        memo,
        memberId,
        memberId);
    return jdbc.queryForObject(
        "SELECT id FROM watch WHERE company_id = ? AND pre_spec_no = ?",
        Long.class,
        companyId,
        preSpecNo);
  }

  /**
   * 사전규격 한 행을 넣는다 (FR-WATCH-01.2). opinionCloseAt은 "2026-11-20 18:00:00" 꼴이고 null이면 마감 없음,
   * bidNoticeNos는 쉼표 구분 본공고 번호이고 null이면 연결 없음.
   */
  protected void insertPreSpec(String preSpecNo, String opinionCloseAt, String bidNoticeNos) {
    jdbc.update(
        "INSERT INTO pre_spec (pre_spec_no, title, opinion_close_at, bid_notice_nos, raw_json,"
            + " collected_at) VALUES (?, '사전규격 제목', ?, ?, '{}', '2026-11-28 10:00:00')",
        preSpecNo,
        opinionCloseAt,
        bidNoticeNos);
  }

  protected void insertChecklistItem(long watchId, String title, int sortOrder) {
    jdbc.update(
        "INSERT INTO plan_checklist_item (watch_id, title, sort_order) VALUES (?, ?, ?)",
        watchId,
        title,
        sortOrder);
  }

  /** 이 테스트의 두 회사 찜 전체 행 수. */
  int watchCount() {
    return jdbc.queryForObject(
        "SELECT COUNT(*) FROM watch WHERE company_id IN (?, ?)",
        Integer.class,
        COMPANY_A,
        COMPANY_B);
  }

  List<Map<String, Object>> watchRows(long companyId) {
    return jdbc.queryForList("SELECT * FROM watch WHERE company_id = ? ORDER BY id", companyId);
  }

  protected Map<String, Object> watchRow(long watchId) {
    return jdbc.queryForMap("SELECT * FROM watch WHERE id = ?", watchId);
  }

  int watchCountOf(long companyId, String bidNo) {
    return jdbc.queryForObject(
        "SELECT COUNT(*) FROM watch WHERE company_id = ? AND bid_no = ?",
        Integer.class,
        companyId,
        bidNo);
  }

  int watchCountOfPreSpec(long companyId, String preSpecNo) {
    return jdbc.queryForObject(
        "SELECT COUNT(*) FROM watch WHERE company_id = ? AND pre_spec_no = ?",
        Integer.class,
        companyId,
        preSpecNo);
  }

  int checklistCount() {
    return jdbc.queryForObject(
        "SELECT COUNT(*) FROM plan_checklist_item c JOIN watch w ON c.watch_id = w.id"
            + " WHERE w.company_id IN (?, ?)",
        Integer.class,
        COMPANY_A,
        COMPANY_B);
  }

  protected static long asLong(Object value) {
    return ((Number) value).longValue();
  }
}
