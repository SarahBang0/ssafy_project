package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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

/** FR-DATA-03.2 초기 적재 전체 실행. 가짜 Client(docs/samples) + H2 + 고정 시계(KST). */
@SpringBootTest
@ExtendWith(OutputCaptureExtension.class)
class InitialBidLoaderTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 30, 14, 0);
  private static final LocalDateTime START = LocalDateTime.of(2026, 8, 30, 14, 0);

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

  @Autowired InitialBidLoader loader;
  @Autowired MutableClock clock;
  @Autowired DataSource dataSource;
  @MockitoSpyBean CollectLogMapper collectLogMapper;
  @MockitoBean G2bBidClient client;
  @MockitoBean G2bRetrySleeper sleeper;
  @MockitoSpyBean BidRangeIngestor ingestor;
  @MockitoSpyBean InitialLoadRangeCalculator calculator;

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

  private G2bApiException stubSecondRangeFails() {
    G2bApiException failure =
        new G2bApiException("22", "LIMITED_NUMBER_OF_SERVICE_REQUESTS_EXCEEDS");
    when(client.fetchPage(eq("202609301400"), anyString(), anyInt(), anyInt())).thenThrow(failure);
    return failure;
  }

  // 1
  @Test
  void 이력이_없으면_세_구간을_오래된_순으로_받고_저장한_뒤_SUCCESS_한_행을_쓴다() {
    // Given: collect_log 비어 있음, 현재 2026-11-30 14:00

    // When
    loader.load();

    // Then
    // BUG-172: 조회 기간 7일 미만 → 6일 창으로 나눠 부름
    InOrder order = inOrder(client);
    order.verify(client).fetchPage("202608301400", "202609051400", 1, 999);
    order.verify(client).fetchPage("202609051400", "202609111400", 1, 999);
    order.verify(client).fetchPage("202609111400", "202609171400", 1, 999);
    order.verify(client).fetchPage("202609171400", "202609231400", 1, 999);
    order.verify(client).fetchPage("202609231400", "202609291400", 1, 999);
    order.verify(client).fetchPage("202609291400", "202609301400", 1, 999);
    order.verify(client).fetchPage("202609301400", "202610061400", 1, 999);
    order.verify(client).fetchPage("202610061400", "202610121400", 1, 999);
    order.verify(client).fetchPage("202610121400", "202610181400", 1, 999);
    order.verify(client).fetchPage("202610181400", "202610241400", 1, 999);
    order.verify(client).fetchPage("202610241400", "202610301400", 1, 999);
    order.verify(client).fetchPage("202610301400", "202611051400", 1, 999);
    order.verify(client).fetchPage("202611051400", "202611111400", 1, 999);
    order.verify(client).fetchPage("202611111400", "202611171400", 1, 999);
    order.verify(client).fetchPage("202611171400", "202611231400", 1, 999);
    order.verify(client).fetchPage("202611231400", "202611291400", 1, 999);
    order.verify(client).fetchPage("202611291400", "202611301400", 1, 999);
    assertThat(count("bid_notice")).isGreaterThan(0);
    List<Map<String, Object>> rows =
        jdbc.queryForList("SELECT * FROM collect_log WHERE job_type = 'BID'");
    assertThat(rows).hasSize(1);
    Map<String, Object> row = rows.get(0);
    assertThat(row.get("STATUS")).isEqualTo("SUCCESS");
    assertThat(((Timestamp) row.get("RANGE_START")).toLocalDateTime()).isEqualTo(START);
    assertThat(((Timestamp) row.get("RANGE_END")).toLocalDateTime()).isEqualTo(NOW);
    assertThat(((Timestamp) row.get("STARTED_AT")).toLocalDateTime()).isEqualTo(NOW);
    assertThat(((Timestamp) row.get("FINISHED_AT")).toLocalDateTime()).isEqualTo(NOW);
    assertThat(row.get("ERROR_CODE")).isNull();
    assertThat(row.get("ERROR_MESSAGE")).isNull();
    assertThat(collectLogMapper.findLastBidSuccessEnd()).contains(NOW);
  }

  // 2
  @Test
  void 세_구간_결과를_더해_IngestResult로_돌려준다() {
    // Given
    doReturn(new IngestResult(1, 2, 0))
        .doReturn(new IngestResult(1, 0, 0))
        .doReturn(new IngestResult(1, 3, 1))
        .when(ingestor)
        .ingest(any(), any());

    // When
    IngestResult result = loader.load();

    // Then
    assertThat(result).isEqualTo(new IngestResult(3, 5, 1));
  }

  // 3
  @Test
  void 세_구간_모두_0건이어도_성공하고_SUCCESS를_쓴다() {
    // Given
    when(client.fetchPage(anyString(), anyString(), anyInt(), anyInt()))
        .thenReturn(BidSampleFixture.emptyPage());

    // When
    IngestResult result = loader.load();

    // Then
    // BUG-172: 조회 기간 7일 미만 → 6일 창으로 나눠 부름
    assertThat(result).isEqualTo(new IngestResult(17, 0, 0));
    assertThat(bidSuccessCount(START, NOW)).isEqualTo(1);
  }

  // 4
  @Test
  void 두_번째_구간이_실패하면_같은_예외를_던지고_SUCCESS_없이_첫_구간_데이터만_남는다(CapturedOutput output) {
    // Given
    G2bApiException failure = stubSecondRangeFails();

    // When / Then
    assertThatThrownBy(() -> loader.load()).isSameAs(failure);
    verify(client, never()).fetchPage(eq("202610301400"), anyString(), anyInt(), anyInt());
    assertThat(bidSuccessCount(START, NOW)).isZero();
    assertThat(count("bid_notice")).isGreaterThan(0);
    assertThat(output.getAll()).contains("ERROR").contains("202609301400");
  }

  // 5
  @Test
  void 실패한_뒤_다시_실행하면_처음_구간부터_받고_행_수는_한_번에_성공했을_때와_같다() {
    // Given
    G2bApiException failure = stubSecondRangeFails();
    assertThatThrownBy(() -> loader.load()).isSameAs(failure);
    when(client.fetchPage(eq("202609301400"), anyString(), anyInt(), anyInt()))
        .thenReturn(BidSampleFixture.samplePage());
    clearInvocations(client);

    // When
    loader.load();

    // Then
    // BUG-172: 조회 기간 7일 미만 → 6일 창으로 나눠 부름
    InOrder order = inOrder(client);
    order.verify(client).fetchPage("202608301400", "202609051400", 1, 999);
    order.verify(client).fetchPage("202609051400", "202609111400", 1, 999);
    order.verify(client).fetchPage("202609111400", "202609171400", 1, 999);
    order.verify(client).fetchPage("202609171400", "202609231400", 1, 999);
    order.verify(client).fetchPage("202609231400", "202609291400", 1, 999);
    order.verify(client).fetchPage("202609291400", "202609301400", 1, 999);
    order.verify(client).fetchPage("202609301400", "202610061400", 1, 999);
    order.verify(client).fetchPage("202610061400", "202610121400", 1, 999);
    order.verify(client).fetchPage("202610121400", "202610181400", 1, 999);
    order.verify(client).fetchPage("202610181400", "202610241400", 1, 999);
    order.verify(client).fetchPage("202610241400", "202610301400", 1, 999);
    order.verify(client).fetchPage("202610301400", "202611051400", 1, 999);
    order.verify(client).fetchPage("202611051400", "202611111400", 1, 999);
    order.verify(client).fetchPage("202611111400", "202611171400", 1, 999);
    order.verify(client).fetchPage("202611171400", "202611231400", 1, 999);
    order.verify(client).fetchPage("202611231400", "202611291400", 1, 999);
    order.verify(client).fetchPage("202611291400", "202611301400", 1, 999);
    assertThat(count("bid_notice")).isEqualTo(10);
    assertThat(bidSuccessCount(START, NOW)).isEqualTo(1);
  }

  // 6
  @Test
  void BID_SUCCESS가_이미_있으면_Client를_부르지_않고_collect_log가_그대로이며_0건을_돌려준다() {
    // Given
    insertLog("BID", "SUCCESS", LocalDateTime.of(2026, 11, 30, 12, 0));

    // When
    IngestResult result = loader.load();

    // Then
    verify(client, never()).fetchPage(anyString(), anyString(), anyInt(), anyInt());
    assertThat(count("collect_log")).isEqualTo(1);
    assertThat(result).isEqualTo(new IngestResult(0, 0, 0));
  }

  // 7
  @Test
  void PRE_SPEC_SUCCESS와_BID_FAILED_RUNNING만_있으면_이력_없음으로_보고_적재한다() {
    // Given
    insertLog("PRE_SPEC", "SUCCESS", LocalDateTime.of(2026, 11, 30, 13, 0));
    insertLog("BID", "FAILED", LocalDateTime.of(2026, 11, 30, 12, 0));
    insertLog("BID", "RUNNING", LocalDateTime.of(2026, 11, 30, 13, 30));

    // When
    loader.load();

    // Then
    // BUG-172: 조회 기간 7일 미만 → 6일 창으로 나눠 부름
    verify(client, times(17)).fetchPage(anyString(), anyString(), anyInt(), anyInt());
    assertThat(bidSuccessCount(START, NOW)).isEqualTo(1);
  }

  // 8
  @Test
  void 적재_중_시계가_흘러도_구간은_한_번만_계산하고_시작_시각과_끝은_처음_14시다() {
    // Given
    doAnswer(
            invocation -> {
              clock.setKst(LocalDateTime.of(2026, 11, 30, 14, 5));
              return invocation.callRealMethod();
            })
        .doCallRealMethod()
        .when(ingestor)
        .ingest(any(), any());

    // When
    loader.load();

    // Then
    verify(calculator, times(1)).calculate();
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "SELECT * FROM collect_log WHERE job_type = 'BID' AND status = 'SUCCESS'");
    assertThat(rows).hasSize(1);
    assertThat(((Timestamp) rows.get(0).get("STARTED_AT")).toLocalDateTime()).isEqualTo(NOW);
    assertThat(((Timestamp) rows.get(0).get("RANGE_END")).toLocalDateTime()).isEqualTo(NOW);
  }

  // ---- FR-DATA-05.9 초기 적재 이력·재시도·22 ----

  private static final LocalDateTime AT_20 = LocalDateTime.of(2026, 11, 30, 14, 0, 20);
  private static final String RANGE_2 = "구간 202609301400~202610301400: ";

  /** 기본 응답은 빈 쪽, 1구간 첫 창에만 샘플 10건. 시작 시계는 14:00:20. */
  private void givenFirstRangeOnlyHasData() {
    clock.setKst(AT_20);
    when(client.fetchPage(anyString(), anyString(), anyInt(), anyInt()))
        .thenReturn(BidSampleFixture.emptyPage());
    when(client.fetchPage(eq("202608301400"), anyString(), anyInt(), anyInt()))
        .thenReturn(BidSampleFixture.samplePage());
  }

  /** 샘플 index번째 공고 하나만 담은 쪽. title이 null이면 공고명을 뺀다. */
  private static G2bBidPage singleItemPage(int index, String title) {
    G2bBidNotice item = BidSampleFixture.samplePage().items().get(index);
    Map<String, String> fields = new LinkedHashMap<>(item.fields());
    fields.put("bidNtceNm", title);
    return new G2bBidPage(
        "00", 1, 1, 999, new ArrayList<>(List.of(new G2bBidNotice(fields, item.rawJson()))));
  }

  private List<Map<String, Object>> rowsOf(String status) {
    return jdbc.queryForList(
        "SELECT * FROM collect_log WHERE job_type = 'BID' AND status = ? ORDER BY id", status);
  }

  private static LocalDateTime time(Map<String, Object> row, String column) {
    Timestamp t = (Timestamp) row.get(column);
    return t == null ? null : t.toLocalDateTime();
  }

  /** 2구간 첫 창이 예외로 실패하고, 그 시각에 시계를 14:03:00으로 옮긴다. */
  private void stubSecondRangeFirstWindowThrows(RuntimeException failure) {
    when(client.fetchPage(eq("202609301400"), anyString(), anyInt(), anyInt()))
        .thenAnswer(
            inv -> {
              clock.setKst(LocalDateTime.of(2026, 11, 30, 14, 3, 0));
              throw failure;
            });
  }

  // 05.9-1
  @Test
  void 정상_적재는_첫_호출_때_이미_RUNNING_행이_있고_같은_행이_SUCCESS로_끝나며_결과에_신규_변경이_들어간다() {
    // Given
    givenFirstRangeOnlyHasData();
    AtomicReference<List<Map<String, Object>>> seen = new AtomicReference<>();
    when(client.fetchPage(eq("202608301400"), anyString(), anyInt(), anyInt()))
        .thenAnswer(
            inv -> {
              seen.set(jdbc.queryForList("SELECT * FROM collect_log WHERE job_type = 'BID'"));
              return BidSampleFixture.samplePage();
            });
    when(client.fetchPage(eq("202609301400"), anyString(), anyInt(), anyInt()))
        .thenReturn(singleItemPage(0, "바뀐 공고명"));
    when(client.fetchPage(eq("202610301400"), anyString(), anyInt(), anyInt()))
        .thenReturn(singleItemPage(2, null));
    when(client.fetchPage(eq("202611291400"), anyString(), anyInt(), anyInt()))
        .thenAnswer(
            inv -> {
              clock.setKst(LocalDateTime.of(2026, 11, 30, 14, 7, 30));
              return BidSampleFixture.emptyPage();
            });

    // When
    IngestResult result = loader.load();

    // Then
    List<Map<String, Object>> running = seen.get();
    assertThat(running).hasSize(1);
    assertThat(running.get(0).get("STATUS")).isEqualTo("RUNNING");
    assertThat(time(running.get(0), "RANGE_START")).isEqualTo(START);
    assertThat(time(running.get(0), "RANGE_END")).isEqualTo(NOW);
    assertThat(time(running.get(0), "STARTED_AT")).isEqualTo(AT_20);
    assertThat(running.get(0).get("FINISHED_AT")).isNull();
    List<Map<String, Object>> rows =
        jdbc.queryForList("SELECT * FROM collect_log WHERE job_type = 'BID'");
    assertThat(rows).hasSize(1);
    Map<String, Object> row = rows.get(0);
    assertThat(row.get("ID")).isEqualTo(running.get(0).get("ID"));
    assertThat(row.get("STATUS")).isEqualTo("SUCCESS");
    assertThat(row.get("INSERTED_COUNT")).isEqualTo(10);
    assertThat(row.get("UPDATED_COUNT")).isEqualTo(1);
    assertThat(row.get("FAILED_COUNT")).isEqualTo(1);
    assertThat(row.get("RETRY_COUNT")).isEqualTo(0);
    assertThat(time(row, "FINISHED_AT")).isEqualTo(LocalDateTime.of(2026, 11, 30, 14, 7, 30));
    assertThat(result).isEqualTo(new IngestResult(17, 11, 1, 10, 1));
  }

  // 05.9-2
  @Test
  void 구간마다_재시도한_뒤_성공하면_재시도_수를_합쳐_SUCCESS_행에_남긴다() {
    // Given
    givenFirstRangeOnlyHasData();
    when(client.fetchPage(eq("202608301400"), anyString(), anyInt(), anyInt()))
        .thenThrow(new G2bCallException("1구간 실패", null))
        .thenReturn(BidSampleFixture.samplePage());
    when(client.fetchPage(eq("202610301400"), anyString(), anyInt(), anyInt()))
        .thenThrow(new G2bCallException("3구간 실패1", null), new G2bCallException("3구간 실패2", null))
        .thenReturn(BidSampleFixture.emptyPage());

    // When
    loader.load();

    // Then
    List<Map<String, Object>> rows = rowsOf("SUCCESS");
    assertThat(rows).hasSize(1);
    assertThat(rows.get(0).get("RETRY_COUNT")).isEqualTo(3);
    assertThat(count("collect_log")).isEqualTo(1);
  }

  // 05.9-3
  @Test
  void 두_번째_구간_호출_예외가_이어지면_FAILED_행에_구간_메시지와_누적_건수가_남고_세_번째_구간은_부르지_않는다() {
    // Given
    givenFirstRangeOnlyHasData();
    when(client.fetchPage(eq("202608301400"), anyString(), anyInt(), anyInt()))
        .thenThrow(new G2bCallException("1구간 실패", null))
        .thenReturn(BidSampleFixture.samplePage());
    G2bCallException failure = new G2bCallException("2구간 계속 실패", new RuntimeException("timeout"));
    stubSecondRangeFirstWindowThrows(failure);

    // When / Then
    assertThatThrownBy(() -> loader.load()).isSameAs(failure);
    verify(client, times(4)).fetchPage(eq("202609301400"), anyString(), anyInt(), anyInt());
    verify(client, never()).fetchPage(eq("202610301400"), anyString(), anyInt(), anyInt());
    assertThat(count("collect_log")).isEqualTo(1);
    List<Map<String, Object>> failed = rowsOf("FAILED");
    assertThat(failed).hasSize(1);
    Map<String, Object> row = failed.get(0);
    assertThat(time(row, "RANGE_START")).isEqualTo(START);
    assertThat(time(row, "RANGE_END")).isEqualTo(NOW);
    assertThat(row.get("ERROR_CODE")).isNull();
    assertThat((String) row.get("ERROR_MESSAGE")).startsWith(RANGE_2).contains("2구간 계속 실패");
    assertThat(row.get("INSERTED_COUNT")).isEqualTo(10);
    assertThat(row.get("UPDATED_COUNT")).isEqualTo(0);
    assertThat(row.get("FAILED_COUNT")).isEqualTo(0);
    assertThat(row.get("RETRY_COUNT")).isEqualTo(4);
    assertThat(time(row, "FINISHED_AT")).isEqualTo(LocalDateTime.of(2026, 11, 30, 14, 3, 0));
    assertThat(count("bid_notice")).isEqualTo(10);
  }

  // 05.9-4
  @Test
  void 두_번째_구간에서_22가_나면_다시_부르지_않고_FAILED_22와_구간_메시지를_남긴다() {
    // Given
    givenFirstRangeOnlyHasData();
    G2bApiException quota = stubSecondRangeFails();

    // When / Then
    assertThatThrownBy(() -> loader.load()).isSameAs(quota);
    verify(client, times(1)).fetchPage(eq("202609301400"), anyString(), anyInt(), anyInt());
    List<Map<String, Object>> failed = rowsOf("FAILED");
    assertThat(failed).hasSize(1);
    Map<String, Object> row = failed.get(0);
    assertThat(row.get("ERROR_CODE")).isEqualTo("22");
    assertThat((String) row.get("ERROR_MESSAGE"))
        .startsWith(RANGE_2)
        .contains("LIMITED_NUMBER_OF_SERVICE_REQUESTS_EXCEEDS");
    assertThat(row.get("INSERTED_COUNT")).isEqualTo(10);
    assertThat(row.get("RETRY_COUNT")).isEqualTo(0);
  }

  // 05.9-5 ①
  @Test
  void 예외_메시지가_1000자여도_저장_길이는_1000자이고_실패한_구간이_앞에_남는다() {
    // Given
    givenFirstRangeOnlyHasData();
    IllegalStateException failure = new IllegalStateException("가".repeat(1000));
    stubSecondRangeFirstWindowThrows(failure);

    // When / Then
    assertThatThrownBy(() -> loader.load()).isSameAs(failure);
    List<Map<String, Object>> failed = rowsOf("FAILED");
    assertThat(failed).hasSize(1);
    String message = (String) failed.get(0).get("ERROR_MESSAGE");
    assertThat(message).hasSize(1000).startsWith(RANGE_2);
  }

  // 05.9-5 ②
  @Test
  void 예외_메시지가_없으면_구간과_예외_클래스_이름이_남는다() {
    // Given
    givenFirstRangeOnlyHasData();
    IllegalStateException failure = new IllegalStateException();
    stubSecondRangeFirstWindowThrows(failure);

    // When / Then
    assertThatThrownBy(() -> loader.load()).isSameAs(failure);
    List<Map<String, Object>> failed = rowsOf("FAILED");
    assertThat(failed).hasSize(1);
    assertThat(failed.get(0).get("ERROR_MESSAGE")).isEqualTo(RANGE_2 + "IllegalStateException");
  }

  // 05.9-6 ①
  @Test
  void RUNNING_INSERT가_DB_예외면_같은_예외를_던지고_Client를_부르지_않으며_행이_없다() {
    // Given
    givenFirstRangeOnlyHasData();
    DataAccessException failure = new DataIntegrityViolationException("이력 시작 실패");
    doThrow(failure).when(collectLogMapper).insertRunning(any());

    // When / Then
    assertThatThrownBy(() -> loader.load()).isSameAs(failure);
    verify(client, never()).fetchPage(anyString(), anyString(), anyInt(), anyInt());
    assertThat(count("collect_log")).isZero();
  }

  // 05.9-6 ②
  @Test
  void SUCCESS로_바꾸는_UPDATE가_DB_예외면_전체_구간을_ERROR로_남기고_같은_예외를_던지며_행은_RUNNING으로_남는다(
      CapturedOutput output) {
    // Given
    givenFirstRangeOnlyHasData();
    DataAccessException failure = new DataIntegrityViolationException("이력 갱신 실패");
    doThrow(failure)
        .when(collectLogMapper)
        .updateSuccess(anyLong(), anyInt(), anyInt(), anyInt(), anyInt(), any());

    // When / Then
    assertThatThrownBy(() -> loader.load()).isSameAs(failure);
    assertThat(output.getAll().lines())
        .anyMatch(
            line ->
                line.contains("ERROR")
                    && line.contains("202608301400")
                    && line.contains("202611301400"));
    assertThat(rowsOf("RUNNING")).hasSize(1);
    assertThat(rowsOf("FAILED")).isEmpty();
    assertThat(rowsOf("SUCCESS")).isEmpty();
    assertThat(count("bid_notice")).isEqualTo(10);
  }

  // 05.9-6 ③
  @Test
  void 실패_뒤_FAILED로_바꾸는_UPDATE도_DB_예외면_원래_예외를_던지고_기록_예외는_suppressed로_붙으며_행은_RUNNING이다() {
    // Given
    givenFirstRangeOnlyHasData();
    G2bApiException quota = stubSecondRangeFails();
    DataAccessException recordFailure = new DataIntegrityViolationException("이력 실패 기록 실패");
    doThrow(recordFailure)
        .when(collectLogMapper)
        .updateFailed(anyLong(), any(), any(), anyInt(), anyInt(), anyInt(), anyInt(), any());

    // When / Then
    assertThatThrownBy(() -> loader.load()).isSameAs(quota);
    assertThat(quota.getSuppressed()).contains(recordFailure);
    assertThat(rowsOf("RUNNING")).hasSize(1);
    assertThat(rowsOf("FAILED")).isEmpty();
  }

  // 05.9-7
  @Test
  void 실패한_뒤_다시_실행하면_FAILED_행은_그대로_두고_새_행이_SUCCESS로_끝나며_공고는_늘지_않는다() {
    // Given
    givenFirstRangeOnlyHasData();
    G2bApiException quota = stubSecondRangeFails();
    assertThatThrownBy(() -> loader.load()).isSameAs(quota);
    Map<String, Object> failedBefore = rowsOf("FAILED").get(0);
    when(client.fetchPage(eq("202609301400"), anyString(), anyInt(), anyInt()))
        .thenReturn(BidSampleFixture.samplePage());

    // When
    loader.load();

    // Then
    assertThat(rowsOf("FAILED")).containsExactly(failedBefore);
    List<Map<String, Object>> success = rowsOf("SUCCESS");
    assertThat(success).hasSize(1);
    assertThat(success.get(0).get("INSERTED_COUNT")).isEqualTo(0);
    assertThat(success.get(0).get("UPDATED_COUNT")).isEqualTo(0);
    assertThat(success.get(0).get("FAILED_COUNT")).isEqualTo(0);
    assertThat(count("collect_log")).isEqualTo(2);
    assertThat(count("bid_notice")).isEqualTo(10);
  }
}
