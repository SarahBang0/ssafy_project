package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.bidalarm.bid.mapper.BidNoticeMapper;
import com.ssafy.bidalarm.bid.mapper.CollectLogMapper;
import com.ssafy.bidalarm.global.client.G2bApiException;
import com.ssafy.bidalarm.global.client.G2bBidClient;
import com.ssafy.bidalarm.global.client.G2bBidNotice;
import com.ssafy.bidalarm.global.client.G2bBidPage;
import com.ssafy.bidalarm.global.client.G2bCallException;
import com.ssafy.bidalarm.global.client.G2bRetrySleeper;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

/** FR-DATA-01.5 한 회차 실행. 가짜 Client(docs/samples) + H2 + 고정 시계(KST). */
@SpringBootTest
@ExtendWith(OutputCaptureExtension.class)
class BidCollectRoundTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 30, 14, 0);
  private static final LocalDateTime RANGE_START = LocalDateTime.of(2026, 11, 30, 11, 30);
  private static final LocalDateTime RANGE_END = LocalDateTime.of(2026, 11, 30, 14, 0);
  private static final LocalDateTime AT_20 = LocalDateTime.of(2026, 11, 30, 14, 0, 20);

  static class MutableClock extends Clock {
    private Instant now;

    void setKst(LocalDateTime kst) {
      this.now = kst.atZone(KST).toInstant();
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
      return now;
    }
  }

  @TestConfiguration
  static class FixedClockConfig {
    @Bean
    @Primary
    MutableClock testClock() {
      return new MutableClock();
    }
  }

  @Autowired BidCollectRound round;
  @Autowired MutableClock clock;
  @Autowired DataSource dataSource;
  @MockitoBean G2bBidClient client;
  @MockitoSpyBean BidNoticeSaver saver;
  @MockitoSpyBean BidNoticeMapper noticeMapper;
  @MockitoSpyBean CollectLogMapper collectLogMapper;
  @MockitoBean G2bRetrySleeper sleeper;

  JdbcTemplate jdbc;

  @BeforeEach
  void setUp() {
    jdbc = new JdbcTemplate(dataSource);
    clean();
    clock.setKst(NOW);
    when(client.fetchPage(anyString(), anyString(), anyInt(), anyInt()))
        .thenReturn(BidSampleFixture.samplePage());
  }

  /** 커밋하는 테스트라 같은 H2를 쓰는 다른 테스트에 행을 남기지 않는다. */
  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM bid_notice");
    jdbc.update("DELETE FROM bid");
    jdbc.update("DELETE FROM collect_log");
  }

  private void insertLog(String jobType, String status, LocalDateTime rangeEnd) {
    jdbc.update(
        "INSERT INTO collect_log (job_type, range_start, range_end, status, started_at)"
            + " VALUES (?, ?, ?, ?, ?)",
        jobType,
        rangeEnd.minusHours(2),
        rangeEnd,
        status,
        rangeEnd);
  }

  private int count(String table) {
    return jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
  }

  private int bidSuccessCount(LocalDateTime start, LocalDateTime end) {
    return jdbc.queryForObject(
        "SELECT COUNT(*) FROM collect_log WHERE job_type = 'BID' AND status = 'SUCCESS'"
            + " AND range_start = ? AND range_end = ?",
        Integer.class,
        start,
        end);
  }

  // 1
  @Test
  void 정상_회차는_겹친_구간으로_Client를_부르고_저장_뒤_SUCCESS_행을_쓴다() {
    // Given
    insertLog("BID", "SUCCESS", LocalDateTime.of(2026, 11, 30, 12, 0));

    // When
    round.runOnce();

    // Then
    verify(client).fetchPage("202611301130", "202611301400", 1, 999);
    assertThat(count("bid_notice")).isEqualTo(10);
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "SELECT * FROM collect_log WHERE range_end = ?", LocalDateTime.of(2026, 11, 30, 14, 0));
    assertThat(rows).hasSize(1);
    Map<String, Object> row = rows.get(0);
    assertThat(row.get("JOB_TYPE")).isEqualTo("BID");
    assertThat(row.get("STATUS")).isEqualTo("SUCCESS");
    assertThat(((Timestamp) row.get("RANGE_START")).toLocalDateTime())
        .isEqualTo(LocalDateTime.of(2026, 11, 30, 11, 30));
    assertThat(((Timestamp) row.get("STARTED_AT")).toLocalDateTime())
        .isEqualTo(LocalDateTime.of(2026, 11, 30, 14, 0));
    assertThat(((Timestamp) row.get("FINISHED_AT")).toLocalDateTime())
        .isEqualTo(LocalDateTime.of(2026, 11, 30, 14, 0));
    assertThat(count("collect_log")).isEqualTo(2);
  }

  // 2
  @Test
  void 마지막_성공은_BID_SUCCESS만_보고_PRE_SPEC_FAILED_RUNNING은_무시한다() {
    // Given
    insertLog("BID", "SUCCESS", LocalDateTime.of(2026, 11, 30, 12, 0));
    insertLog("PRE_SPEC", "SUCCESS", LocalDateTime.of(2026, 11, 30, 15, 0));
    insertLog("BID", "FAILED", LocalDateTime.of(2026, 11, 30, 13, 0));
    insertLog("BID", "RUNNING", LocalDateTime.of(2026, 11, 30, 13, 30));

    // When
    round.runOnce();

    // Then
    verify(client).fetchPage("202611301130", "202611301400", 1, 999);
  }

  // 5
  @Test
  void Client가_0건을_줘도_SUCCESS를_기록하고_끝이_앞으로_간다() {
    // Given
    insertLog("BID", "SUCCESS", LocalDateTime.of(2026, 11, 30, 12, 0));
    when(client.fetchPage(anyString(), anyString(), anyInt(), anyInt()))
        .thenReturn(BidSampleFixture.emptyPage());

    // When
    round.runOnce();

    // Then
    assertThat(
            bidSuccessCount(
                LocalDateTime.of(2026, 11, 30, 11, 30), LocalDateTime.of(2026, 11, 30, 14, 0)))
        .isEqualTo(1);
  }

  // 6a
  @Test
  void Client가_한도초과_예외를_던지면_그대로_밖으로_나가고_SUCCESS를_쓰지_않고_구간을_로그에_남긴다(CapturedOutput output) {
    // Given
    insertLog("BID", "SUCCESS", LocalDateTime.of(2026, 11, 30, 12, 0));
    G2bApiException quota = new G2bApiException("22", "LIMITED_NUMBER_OF_SERVICE_REQUESTS_EXCEEDS");
    when(client.fetchPage(anyString(), anyString(), anyInt(), anyInt())).thenThrow(quota);

    // When / Then
    assertThatThrownBy(() -> round.runOnce()).isSameAs(quota);
    assertThat(bidSuccessCount(RANGE_START, RANGE_END)).isZero();
    assertThat(output.getAll()).contains("ERROR").contains("202611301130");
  }

  // 6b
  @Test
  void 저장이_DB_예외로_실패하면_그대로_밖으로_나가고_SUCCESS를_쓰지_않고_구간을_로그에_남긴다(CapturedOutput output) {
    // Given
    insertLog("BID", "SUCCESS", LocalDateTime.of(2026, 11, 30, 12, 0));
    DataAccessException failure = new DataIntegrityViolationException("저장 실패");
    doThrow(failure).when(saver).save(any());

    // When / Then
    assertThatThrownBy(() -> round.runOnce()).isSameAs(failure);
    assertThat(bidSuccessCount(RANGE_START, RANGE_END)).isZero();
    assertThat(output.getAll()).contains("ERROR").contains("202611301130");
  }

  // 7
  @Test
  void 취소_반영이_실패하면_저장된_공고는_남고_SUCCESS는_없고_예외를_다시_던진다(CapturedOutput output) {
    // Given
    insertLog("BID", "SUCCESS", LocalDateTime.of(2026, 11, 30, 12, 0));
    RuntimeException failure = new IllegalStateException("취소 반영 실패");
    doThrow(failure).when(noticeMapper).markCanceledNotices();

    // When / Then
    assertThatThrownBy(() -> round.runOnce()).isSameAs(failure);
    assertThat(count("bid_notice")).isEqualTo(10);
    assertThat(bidSuccessCount(RANGE_START, RANGE_END)).isZero();
    assertThat(output.getAll()).contains("ERROR").contains("202611301130");
  }

  // 8a
  @Test
  void 성공_이력이_없으면_Client를_부르지_않고_collect_log에_쓰지_않고_WARN을_남긴다(CapturedOutput output) {
    // Given: collect_log 비어 있음

    // When
    round.runOnce();

    // Then
    verify(client, never()).fetchPage(anyString(), anyString(), anyInt(), anyInt());
    assertThat(count("collect_log")).isZero();
    assertThat(output.getAll()).contains("WARN");
  }

  // 8b
  @Test
  void 마지막_성공_끝이_현재보다_늦으면_Client를_부르지_않고_collect_log가_그대로다() {
    // Given
    insertLog("BID", "SUCCESS", LocalDateTime.of(2026, 11, 30, 15, 0));

    // When
    round.runOnce();

    // Then
    verify(client, never()).fetchPage(anyString(), anyString(), anyInt(), anyInt());
    assertThat(count("collect_log")).isEqualTo(1);
  }

  // 9
  @Test
  void 구간이_31일을_넘으면_시작부터_31일만_받고_그_끝을_SUCCESS로_기록한다() {
    // Given
    insertLog("BID", "SUCCESS", LocalDateTime.of(2026, 10, 1, 12, 0));

    // When
    round.runOnce();

    // Then
    // BUG-172: 조회 기간 7일 미만 → 6일 창으로 나눠 부름
    InOrder order = inOrder(client);
    order.verify(client).fetchPage("202610011130", "202610071130", 1, 999);
    order.verify(client).fetchPage("202610071130", "202610131130", 1, 999);
    order.verify(client).fetchPage("202610131130", "202610191130", 1, 999);
    order.verify(client).fetchPage("202610191130", "202610251130", 1, 999);
    order.verify(client).fetchPage("202610251130", "202610311130", 1, 999);
    order.verify(client).fetchPage("202610311130", "202611011130", 1, 999);
    verify(client, never()).fetchPage("202610011130", "202611011130", 1, 999);
    assertThat(
            bidSuccessCount(
                LocalDateTime.of(2026, 10, 1, 11, 30), LocalDateTime.of(2026, 11, 1, 11, 30)))
        .isEqualTo(1);
  }

  // ---- FR-DATA-05.5 공고 정기 회차 이력 ----

  private void givenLastSuccessAndClock() {
    insertLog("BID", "SUCCESS", LocalDateTime.of(2026, 11, 30, 12, 0));
    clock.setKst(AT_20);
  }

  private List<Map<String, Object>> rowsOf(String status) {
    return jdbc.queryForList(
        "SELECT * FROM collect_log WHERE job_type = 'BID' AND status = ? AND range_end = ?"
            + " ORDER BY id",
        status,
        RANGE_END);
  }

  private static LocalDateTime time(Map<String, Object> row, String column) {
    Timestamp t = (Timestamp) row.get(column);
    return t == null ? null : t.toLocalDateTime();
  }

  /** 샘플 10건 중 index번째 공고의 공고명을 바꾼 쪽(null이면 뺀 쪽)으로 갈아 끼운다. */
  private static G2bBidPage pageWithTitle(G2bBidPage page, int index, String title) {
    List<G2bBidNotice> items = new ArrayList<>(page.items());
    Map<String, String> fields = new LinkedHashMap<>(items.get(index).fields());
    fields.put("bidNtceNm", title);
    items.set(index, new G2bBidNotice(fields, items.get(index).rawJson()));
    return new G2bBidPage(
        page.resultCode(), page.totalCount(), page.pageNo(), page.numOfRows(), items);
  }

  // 05.5-1
  @Test
  void 정상_회차는_Client를_부를_때_이미_RUNNING_행이_있고_같은_행이_SUCCESS로_끝난다() {
    // Given
    givenLastSuccessAndClock();
    AtomicReference<List<Map<String, Object>>> seen = new AtomicReference<>();
    when(client.fetchPage(anyString(), anyString(), anyInt(), anyInt()))
        .thenAnswer(
            inv -> {
              seen.set(
                  jdbc.queryForList(
                      "SELECT * FROM collect_log WHERE job_type = 'BID' AND range_end = ?",
                      RANGE_END));
              clock.setKst(LocalDateTime.of(2026, 11, 30, 14, 0, 45));
              return BidSampleFixture.samplePage();
            });

    // When
    round.runOnce();

    // Then
    List<Map<String, Object>> running = seen.get();
    assertThat(running).hasSize(1);
    assertThat(running.get(0).get("STATUS")).isEqualTo("RUNNING");
    assertThat(time(running.get(0), "RANGE_START")).isEqualTo(RANGE_START);
    assertThat(time(running.get(0), "STARTED_AT")).isEqualTo(AT_20);
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "SELECT * FROM collect_log WHERE job_type = 'BID' AND range_end = ?", RANGE_END);
    assertThat(rows).hasSize(1);
    Map<String, Object> row = rows.get(0);
    assertThat(row.get("ID")).isEqualTo(running.get(0).get("ID"));
    assertThat(row.get("STATUS")).isEqualTo("SUCCESS");
    assertThat(row.get("INSERTED_COUNT")).isEqualTo(10);
    assertThat(row.get("UPDATED_COUNT")).isEqualTo(0);
    assertThat(row.get("FAILED_COUNT")).isEqualTo(0);
    assertThat(row.get("RETRY_COUNT")).isEqualTo(0);
    assertThat(time(row, "FINISHED_AT")).isEqualTo(LocalDateTime.of(2026, 11, 30, 14, 0, 45));
  }

  // 05.5-2
  @Test
  void 재시도_3번_뒤_성공하면_변경_2건_실패_1건_재시도_3이_SUCCESS_행에_남는다() {
    // Given: 14:00 회차로 공고 10건을 먼저 저장
    insertLog("BID", "SUCCESS", LocalDateTime.of(2026, 11, 30, 12, 0));
    round.runOnce();
    LocalDateTime second = LocalDateTime.of(2026, 11, 30, 16, 0);
    clock.setKst(second);
    G2bBidPage page = BidSampleFixture.samplePage();
    page = pageWithTitle(page, 0, "바뀐 공고명 A");
    page = pageWithTitle(page, 1, "바뀐 공고명 B");
    page = pageWithTitle(page, 2, null);
    when(client.fetchPage(anyString(), anyString(), anyInt(), anyInt()))
        .thenThrow(
            new G2bCallException("실패1", null),
            new G2bCallException("실패2", null),
            new G2bCallException("실패3", null))
        .thenReturn(page);

    // When
    round.runOnce();

    // Then
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "SELECT * FROM collect_log WHERE job_type = 'BID' AND range_end = ?", second);
    assertThat(rows).hasSize(1);
    Map<String, Object> row = rows.get(0);
    assertThat(row.get("STATUS")).isEqualTo("SUCCESS");
    assertThat(row.get("INSERTED_COUNT")).isEqualTo(0);
    assertThat(row.get("UPDATED_COUNT")).isEqualTo(2);
    assertThat(row.get("FAILED_COUNT")).isEqualTo(1);
    assertThat(row.get("RETRY_COUNT")).isEqualTo(3);
    assertThat(count("bid_notice")).isEqualTo(10);
  }

  // 05.5-3
  @Test
  void 호출_예외가_4번_이어지면_FAILED_행에_재시도_3과_마지막_메시지가_남고_다음_회차는_같은_구간부터() {
    // Given
    givenLastSuccessAndClock();
    G2bCallException e1 = new G2bCallException("첫째 실패", null);
    G2bCallException e2 = new G2bCallException("둘째 실패", null);
    G2bCallException e3 = new G2bCallException("셋째 실패", null);
    G2bCallException e4 = new G2bCallException("넷째 실패", null);
    when(client.fetchPage(anyString(), anyString(), anyInt(), anyInt()))
        .thenThrow(e1, e2, e3, e4)
        .thenReturn(BidSampleFixture.samplePage());

    // When
    assertThatThrownBy(() -> round.runOnce()).isSameAs(e4);

    // Then
    List<Map<String, Object>> failed = rowsOf("FAILED");
    assertThat(failed).hasSize(1);
    Map<String, Object> row = failed.get(0);
    assertThat(time(row, "RANGE_START")).isEqualTo(RANGE_START);
    assertThat(row.get("RETRY_COUNT")).isEqualTo(3);
    assertThat(row.get("ERROR_CODE")).isNull();
    assertThat(row.get("ERROR_MESSAGE")).isEqualTo("넷째 실패");
    assertThat(row.get("INSERTED_COUNT")).isEqualTo(0);
    assertThat(row.get("UPDATED_COUNT")).isEqualTo(0);
    assertThat(row.get("FAILED_COUNT")).isEqualTo(0);
    assertThat(time(row, "FINISHED_AT")).isEqualTo(AT_20);
    assertThat(bidSuccessCount(RANGE_START, RANGE_END)).isZero();
    round.runOnce();
    verify(client, times(5)).fetchPage("202611301130", "202611301400", 1, 999);
  }

  // 05.5-4
  @Test
  void 한도초과_22가_나면_Client를_한_번만_부르고_FAILED_행에_코드_22와_조달청_메시지가_남는다() {
    // Given
    insertLog("BID", "SUCCESS", LocalDateTime.of(2026, 11, 10, 12, 0));
    clock.setKst(AT_20);
    G2bApiException quota = new G2bApiException("22", "LIMITED_NUMBER_OF_SERVICE_REQUESTS_EXCEEDS");
    when(client.fetchPage(anyString(), anyString(), anyInt(), anyInt())).thenThrow(quota);

    // When / Then
    assertThatThrownBy(() -> round.runOnce()).isSameAs(quota);
    verify(client, times(1)).fetchPage(anyString(), anyString(), anyInt(), anyInt());
    List<Map<String, Object>> failed =
        jdbc.queryForList("SELECT * FROM collect_log WHERE status = 'FAILED'");
    assertThat(failed).hasSize(1);
    Map<String, Object> row = failed.get(0);
    assertThat(row.get("ERROR_CODE")).isEqualTo("22");
    assertThat(row.get("ERROR_MESSAGE")).isEqualTo("LIMITED_NUMBER_OF_SERVICE_REQUESTS_EXCEEDS");
    assertThat(row.get("RETRY_COUNT")).isEqualTo(0);
    assertThat(row.get("INSERTED_COUNT")).isEqualTo(0);
    assertThat(row.get("UPDATED_COUNT")).isEqualTo(0);
    assertThat(row.get("FAILED_COUNT")).isEqualTo(0);
    assertThat(time(row, "FINISHED_AT")).isEqualTo(AT_20);
  }

  // 05.5-5
  @Test
  void 마지막_공고의_공고명이_너무_길어_DB_오류가_나면_FAILED_행이_남고_공고는_하나도_없다() {
    // Given
    givenLastSuccessAndClock();
    when(client.fetchPage(anyString(), anyString(), anyInt(), anyInt()))
        .thenReturn(pageWithTitle(BidSampleFixture.samplePage(), 9, "가".repeat(301)));

    // When / Then
    assertThatThrownBy(() -> round.runOnce()).isInstanceOf(DataAccessException.class);
    List<Map<String, Object>> failed = rowsOf("FAILED");
    assertThat(failed).hasSize(1);
    Map<String, Object> row = failed.get(0);
    assertThat(row.get("INSERTED_COUNT")).isEqualTo(0);
    assertThat(row.get("UPDATED_COUNT")).isEqualTo(0);
    assertThat(row.get("FAILED_COUNT")).isEqualTo(0);
    assertThat(row.get("RETRY_COUNT")).isEqualTo(0);
    assertThat(row.get("ERROR_CODE")).isNull();
    assertThat(row.get("ERROR_MESSAGE")).isNotNull();
    assertThat(time(row, "FINISHED_AT")).isEqualTo(AT_20);
    assertThat(count("bid_notice")).isZero();
  }

  // 05.5-6
  @Test
  void 취소_반영이_DB_예외로_실패하면_FAILED_행에_저장_건수가_남고_다음_회차가_같은_구간을_다시_받는다() {
    // Given
    givenLastSuccessAndClock();
    DataAccessException failure = new DataIntegrityViolationException("취소 반영 실패");
    doThrow(failure).doReturn(0).when(noticeMapper).markCanceledNotices();

    // When
    assertThatThrownBy(() -> round.runOnce()).isSameAs(failure);

    // Then
    assertThat(count("bid_notice")).isEqualTo(10);
    List<Map<String, Object>> failed = rowsOf("FAILED");
    assertThat(failed).hasSize(1);
    Map<String, Object> row = failed.get(0);
    assertThat(row.get("INSERTED_COUNT")).isEqualTo(10);
    assertThat(row.get("UPDATED_COUNT")).isEqualTo(0);
    assertThat(row.get("FAILED_COUNT")).isEqualTo(0);
    assertThat(row.get("RETRY_COUNT")).isEqualTo(0);
    assertThat(row.get("ERROR_CODE")).isNull();
    assertThat(row.get("ERROR_MESSAGE")).isEqualTo("취소 반영 실패");
    assertThat(time(row, "FINISHED_AT")).isEqualTo(AT_20);

    round.runOnce();

    List<Map<String, Object>> success = rowsOf("SUCCESS");
    assertThat(success).hasSize(1);
    assertThat(success.get(0).get("INSERTED_COUNT")).isEqualTo(0);
    assertThat(
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM collect_log WHERE job_type = 'BID' AND range_start = ?"
                    + " AND range_end = ?",
                Integer.class,
                RANGE_START,
                RANGE_END))
        .isEqualTo(2);
    assertThat(count("bid_notice")).isEqualTo(10);
  }

  // 05.5-7
  @Test
  void SUCCESS로_바꾸는_UPDATE가_DB_예외면_구간을_ERROR로_남기고_같은_예외를_던지며_행은_RUNNING으로_남는다(
      CapturedOutput output) {
    // Given
    givenLastSuccessAndClock();
    DataAccessException failure = new DataIntegrityViolationException("이력 갱신 실패");
    doThrow(failure)
        .when(collectLogMapper)
        .updateSuccess(anyLong(), anyInt(), anyInt(), anyInt(), anyInt(), any());

    // When / Then
    assertThatThrownBy(() -> round.runOnce()).isSameAs(failure);
    assertThat(output.getAll().lines())
        .anyMatch(line -> line.contains("ERROR") && line.contains("202611301130"));
    assertThat(rowsOf("RUNNING")).hasSize(1);
    assertThat(rowsOf("FAILED")).isEmpty();
    assertThat(rowsOf("SUCCESS")).isEmpty();
    assertThat(count("bid_notice")).isEqualTo(10);
  }

  // 05.5-8
  @Test
  void RUNNING_INSERT가_DB_예외면_같은_예외를_던지고_Client를_부르지_않으며_이력_행이_늘지_않는다() {
    // Given
    givenLastSuccessAndClock();
    DataAccessException failure = new DataIntegrityViolationException("이력 시작 실패");
    doThrow(failure).when(collectLogMapper).insertRunning(any());

    // When / Then
    assertThatThrownBy(() -> round.runOnce()).isSameAs(failure);
    verify(client, never()).fetchPage(anyString(), anyString(), anyInt(), anyInt());
    assertThat(count("collect_log")).isEqualTo(1);
  }

  // 05.5-9
  @Test
  void 한도초과_뒤_FAILED로_바꾸는_UPDATE도_DB_예외면_22_예외를_던지고_기록_예외는_suppressed로_붙는다(CapturedOutput output) {
    // Given
    givenLastSuccessAndClock();
    G2bApiException quota = new G2bApiException("22", "LIMITED_NUMBER_OF_SERVICE_REQUESTS_EXCEEDS");
    when(client.fetchPage(anyString(), anyString(), anyInt(), anyInt())).thenThrow(quota);
    DataAccessException recordFailure = new DataIntegrityViolationException("이력 실패 기록 실패");
    doThrow(recordFailure)
        .when(collectLogMapper)
        .updateFailed(anyLong(), any(), any(), anyInt(), anyInt(), anyInt(), anyInt(), any());

    // When / Then
    assertThatThrownBy(() -> round.runOnce()).isSameAs(quota);
    assertThat(quota.getSuppressed()).contains(recordFailure);
    assertThat(output.getAll()).contains("ERROR").contains("202611301130");
    assertThat(output.getAll()).contains("이력 실패 기록 실패");
    assertThat(rowsOf("RUNNING")).hasSize(1);
    assertThat(rowsOf("FAILED")).isEmpty();
  }

  // 05.5-10
  @Test
  void 메시지_없는_예외로_실패하면_error_message에_클래스_짧은_이름이_남는다() {
    // Given
    givenLastSuccessAndClock();
    NullPointerException failure = new NullPointerException();
    doThrow(failure).when(saver).save(any());

    // When / Then
    assertThatThrownBy(() -> round.runOnce()).isSameAs(failure);
    List<Map<String, Object>> failed = rowsOf("FAILED");
    assertThat(failed).hasSize(1);
    assertThat(failed.get(0).get("ERROR_MESSAGE")).isEqualTo("NullPointerException");
  }
}
