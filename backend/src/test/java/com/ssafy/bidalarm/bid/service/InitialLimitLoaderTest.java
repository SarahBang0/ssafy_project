package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.bidalarm.bid.mapper.CollectLogMapper;
import com.ssafy.bidalarm.global.client.G2bApiException;
import com.ssafy.bidalarm.global.client.G2bCallException;
import com.ssafy.bidalarm.global.client.G2bLimitClient;
import com.ssafy.bidalarm.global.client.G2bLimitPage;
import com.ssafy.bidalarm.global.client.G2bRetrySleeper;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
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

/** FR-DATA-07.6 제한 초기 적재 전체 실행. 가짜 Client(docs/samples) + H2 + 고정 시계(KST). */
@SpringBootTest
@ExtendWith(OutputCaptureExtension.class)
class InitialLimitLoaderTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 5, 14, 0);
  private static final LocalDateTime START = LocalDateTime.of(2026, 9, 5, 14, 0);
  private static final String B0 = "202609051400";
  private static final String B1 = "202610051400";
  private static final String B2 = "202611051400";
  private static final String B3 = "202612051400";
  private static final String RANGE_2 = "구간 " + B1 + "~" + B2 + ": ";
  // 6일 창 경계 (BUG-172). 구간 1은 5창, 구간 2는 6창(마지막 창은 하루), 구간 3은 5창이다.
  private static final String W1_END = "202609111400";
  private static final String W1_LAST_START = "202609291400";
  private static final String W2_FIRST_END = "202610111400";
  private static final String W2_LAST_START = "202611041400";
  private static final String W3_SECOND_START = "202611111400";
  private static final String W3_LAST_START = "202611291400";
  private static final G2bLimitPage EMPTY = new G2bLimitPage("00", 0, 1, 999, List.of());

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

  @Autowired InitialLimitLoader loader;
  @Autowired MutableClock clock;
  @Autowired DataSource dataSource;
  @MockitoBean G2bLimitClient client;
  @MockitoBean G2bRetrySleeper sleeper;
  @MockitoSpyBean CollectLogMapper collectLogMapper;

  JdbcTemplate jdbc;

  @BeforeEach
  void setUp() {
    jdbc = new JdbcTemplate(dataSource);
    clean();
    clock.setKst(NOW);
    stubSampleOnlyInFirstWindow();
  }

  /** 첫 창(09/05 14:00~09/11 14:00)만 샘플 p1·p2를 주고 나머지 창은 0건으로 응답한다. */
  private void stubSampleOnlyInFirstWindow() {
    LimitSampleFixture.stubEmpty(client);
    for (int pageNo = 1; pageNo <= 2; pageNo++) {
      when(client.fetchRegionPage(eq(B0), eq(W1_END), eq(pageNo), anyInt()))
          .thenReturn(LimitSampleFixture.regionPage(pageNo));
      when(client.fetchLicensePage(eq(B0), eq(W1_END), eq(pageNo), anyInt()))
          .thenReturn(LimitSampleFixture.licensePage(pageNo));
    }
  }

  /** 커밋하는 테스트라 같은 H2를 쓰는 다른 테스트에 행을 남기지 않는다. */
  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM bid_region_limit");
    jdbc.update("DELETE FROM bid_license_limit");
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

  private int limitRowCount() {
    return count("bid_region_limit") + count("bid_license_limit");
  }

  private int logCount() {
    return count("collect_log");
  }

  private int logCount(String jobType, String status) {
    return jdbc.queryForObject(
        "SELECT COUNT(*) FROM collect_log WHERE job_type = ? AND status = ?",
        Integer.class,
        jobType,
        status);
  }

  private List<Map<String, Object>> limitRows(String status) {
    return jdbc.queryForList(
        "SELECT * FROM collect_log WHERE job_type = 'BID_LIMIT' AND status = ? ORDER BY id",
        status);
  }

  private static LocalDateTime time(Map<String, Object> row, String column) {
    Timestamp t = (Timestamp) row.get(column);
    return t == null ? null : t.toLocalDateTime();
  }

  /** 지역·면허 각각 1쪽 호출 수. 샘플 창의 2쪽은 세지 않는다. */
  private void verifyCallCount(int callsPerKind) {
    verify(client, times(callsPerKind)).fetchRegionPage(anyString(), anyString(), eq(1), anyInt());
    verify(client, times(callsPerKind)).fetchLicensePage(anyString(), anyString(), eq(1), anyInt());
  }

  /** 대표 창(첫 창, 구간 경계 창, 마지막 하루 창)이 오래된 것부터 나갔는지 본다. */
  private void verifyWindowsInOrder() {
    InOrder order = inOrder(client);
    order.verify(client).fetchRegionPage(B0, W1_END, 1, 999);
    order.verify(client).fetchRegionPage(W1_LAST_START, B1, 1, 999);
    order.verify(client).fetchRegionPage(B1, W2_FIRST_END, 1, 999);
    order.verify(client).fetchRegionPage(W2_LAST_START, B2, 1, 999);
    order.verify(client).fetchRegionPage(B2, W3_SECOND_START, 1, 999);
    order.verify(client).fetchRegionPage(W3_LAST_START, B3, 1, 999);
  }

  private void verifyNoClientCall() {
    verify(client, never()).fetchRegionPage(anyString(), anyString(), anyInt(), anyInt());
    verify(client, never()).fetchLicensePage(anyString(), anyString(), anyInt(), anyInt());
  }

  // 07.6-1 ①
  @Test
  void 이력이_없으면_세_구간을_6일_창으로_나눠_오래된_순으로_받는다() {
    // Given: collect_log 비어 있음, 현재 2026-12-05 14:00

    // When
    loader.load();

    // Then
    verifyWindowsInOrder();
    verifyCallCount(16);
  }

  // 07.6-1 ②
  @Test
  void 첫_Client_호출_때_전체_구간_RUNNING_한_행이_이미_있다() {
    // Given
    AtomicReference<List<Map<String, Object>>> seen = new AtomicReference<>();
    when(client.fetchRegionPage(eq(B0), anyString(), eq(1), anyInt()))
        .thenAnswer(
            inv -> {
              seen.compareAndSet(
                  null,
                  jdbc.queryForList("SELECT * FROM collect_log WHERE job_type = 'BID_LIMIT'"));
              return LimitSampleFixture.regionPage(1);
            });

    // When
    loader.load();

    // Then
    List<Map<String, Object>> running = seen.get();
    assertThat(running).hasSize(1);
    assertThat(running.get(0).get("STATUS")).isEqualTo("RUNNING");
    assertThat(time(running.get(0), "RANGE_START")).isEqualTo(START);
    assertThat(time(running.get(0), "RANGE_END")).isEqualTo(NOW);
    assertThat(time(running.get(0), "STARTED_AT")).isEqualTo(NOW);
  }

  // 07.6-1 ③
  @Test
  void 끝나면_같은_행이_전체_구간_SUCCESS로_바뀌고_BID_LIMIT_행은_하나다() {
    // Given
    clock.setKst(NOW);

    // When
    loader.load();

    // Then
    List<Map<String, Object>> rows =
        jdbc.queryForList("SELECT * FROM collect_log WHERE job_type = 'BID_LIMIT'");
    assertThat(rows).hasSize(1);
    Map<String, Object> row = rows.get(0);
    assertThat(row.get("STATUS")).isEqualTo("SUCCESS");
    assertThat(time(row, "RANGE_START")).isEqualTo(START);
    assertThat(time(row, "RANGE_END")).isEqualTo(NOW);
    assertThat(row.get("ERROR_CODE")).isNull();
    assertThat(logCount()).isEqualTo(1);
  }

  // 07.6-1 ④
  @Test
  void SUCCESS_행의_건수는_돌려준_결과와_같고_신규는_샘플의_504건이다() {
    // Given

    // When
    LimitSaveResult result = loader.load();

    // Then
    Map<String, Object> row = limitRows("SUCCESS").get(0);
    assertThat(result.inserted()).isEqualTo(504);
    assertThat(row.get("INSERTED_COUNT")).isEqualTo(result.inserted());
    assertThat(row.get("UPDATED_COUNT")).isEqualTo(result.updated());
    assertThat(row.get("FAILED_COUNT")).isEqualTo(result.skipped());
    assertThat(limitRowCount()).isPositive();
  }

  // 07.6-1 ⑤
  @Test
  void 구간마다_쓴_재시도_횟수가_합쳐져_SUCCESS_행에_남는다() {
    // Given: 첫 창 지역 1번, 세 번째 구간 첫 창 면허 1번 실패 뒤 성공
    when(client.fetchRegionPage(eq(B0), eq(W1_END), eq(1), anyInt()))
        .thenThrow(new G2bCallException("1구간 실패", null))
        .thenReturn(LimitSampleFixture.regionPage(1));
    when(client.fetchLicensePage(eq(B2), eq(W3_SECOND_START), eq(1), anyInt()))
        .thenThrow(new G2bCallException("3구간 실패", null))
        .thenReturn(EMPTY);

    // When
    loader.load();

    // Then
    assertThat(limitRows("SUCCESS").get(0).get("RETRY_COUNT")).isEqualTo(2);
  }

  // 07.6-2
  @Test
  void BID와_PRE_SPEC_SUCCESS만_있으면_이력_없음으로_보고_세_구간을_모두_받는다() {
    // Given
    insertLog("BID", "SUCCESS", LocalDateTime.of(2026, 12, 5, 12, 0));
    insertLog("PRE_SPEC", "SUCCESS", LocalDateTime.of(2026, 12, 5, 12, 0));

    // When
    loader.load();

    // Then
    verifyCallCount(16);
    assertThat(logCount("BID_LIMIT", "SUCCESS")).isEqualTo(1);
    assertThat(logCount()).isEqualTo(3);
  }

  // 07.6-3 ①
  @Test
  void BID_LIMIT_SUCCESS가_있으면_Client를_부르지_않고_INFO를_남기며_결과는_모두_0이다(CapturedOutput output) {
    // Given
    insertLog("BID_LIMIT", "SUCCESS", LocalDateTime.of(2026, 12, 5, 12, 0));

    // When
    LimitSaveResult result = loader.load();

    // Then
    verifyNoClientCall();
    assertThat(logCount()).isEqualTo(1);
    assertThat(result).isEqualTo(new LimitSaveResult(0, 0, 0));
    assertThat(output.getAll().lines())
        .anyMatch(line -> line.contains("INFO") && line.contains("BID_LIMIT"));
  }

  // 07.6-3 ②
  @Test
  void BID_LIMIT_FAILED_RUNNING만_있으면_이력_없음으로_보고_세_구간을_모두_받는다() {
    // Given
    insertLog("BID_LIMIT", "FAILED", LocalDateTime.of(2026, 12, 5, 12, 0));
    insertLog("BID_LIMIT", "RUNNING", LocalDateTime.of(2026, 12, 5, 13, 0));

    // When
    loader.load();

    // Then
    verifyCallCount(16);
    assertThat(logCount("BID_LIMIT", "SUCCESS")).isEqualTo(1);
  }

  // 07.6-4 ①
  @Test
  void 두_번째_구간이_재시도를_다_쓰면_세_번째는_부르지_않고_같은_예외를_던진다() {
    // Given
    G2bCallException failure = new G2bCallException("2구간 계속 실패", new RuntimeException("timeout"));
    when(client.fetchRegionPage(eq(B1), eq(W2_FIRST_END), anyInt(), anyInt())).thenThrow(failure);

    // When / Then
    assertThatThrownBy(() -> loader.load()).isSameAs(failure);
    verify(client, times(4)).fetchRegionPage(eq(B1), eq(W2_FIRST_END), anyInt(), anyInt());
    verify(client, never()).fetchRegionPage(eq(W2_FIRST_END), anyString(), anyInt(), anyInt());
    verify(client, never()).fetchLicensePage(eq(B1), anyString(), anyInt(), anyInt());
    verify(client, never()).fetchRegionPage(eq(B2), anyString(), anyInt(), anyInt());
    verify(client, never()).fetchLicensePage(eq(B2), anyString(), anyInt(), anyInt());
  }

  // 07.6-4 ②
  @Test
  void 두_번째_구간_실패는_FAILED_행_메시지_맨_앞에_구간이_남고_SUCCESS는_없다() {
    // Given
    when(client.fetchRegionPage(eq(B1), eq(W2_FIRST_END), anyInt(), anyInt()))
        .thenThrow(new G2bCallException("2구간 계속 실패", null));

    // When
    assertThatThrownBy(() -> loader.load()).isInstanceOf(G2bCallException.class);

    // Then
    List<Map<String, Object>> failed = limitRows("FAILED");
    assertThat(failed).hasSize(1);
    Map<String, Object> row = failed.get(0);
    assertThat(time(row, "RANGE_START")).isEqualTo(START);
    assertThat(time(row, "RANGE_END")).isEqualTo(NOW);
    assertThat(row.get("ERROR_CODE")).isNull();
    assertThat((String) row.get("ERROR_MESSAGE")).startsWith(RANGE_2).contains("2구간 계속 실패");
    assertThat(row.get("RETRY_COUNT")).isEqualTo(3);
    assertThat(logCount("BID_LIMIT", "SUCCESS")).isZero();
    assertThat(logCount()).isEqualTo(1);
  }

  // 07.6-4 ③
  @Test
  void 두_번째_구간이_실패해도_첫_구간_제한_행은_남는다() {
    // Given
    when(client.fetchRegionPage(eq(B1), eq(W2_FIRST_END), anyInt(), anyInt()))
        .thenThrow(new G2bCallException("2구간 계속 실패", null));

    // When
    assertThatThrownBy(() -> loader.load()).isInstanceOf(G2bCallException.class);

    // Then
    assertThat(limitRowCount()).isPositive();
  }

  // 07.6-4 ④
  @Test
  void 두_번째_구간에서_22가_나면_다시_부르지_않고_FAILED_22와_구간_메시지를_남긴다() {
    // Given
    G2bApiException quota = new G2bApiException("22", "LIMITED_NUMBER_OF_SERVICE_REQUESTS_EXCEEDS");
    when(client.fetchRegionPage(eq(B1), eq(W2_FIRST_END), anyInt(), anyInt())).thenThrow(quota);

    // When / Then
    assertThatThrownBy(() -> loader.load()).isSameAs(quota);
    verify(client, times(1)).fetchRegionPage(eq(B1), eq(W2_FIRST_END), anyInt(), anyInt());
    verify(client, never()).fetchRegionPage(eq(W2_FIRST_END), anyString(), anyInt(), anyInt());
    verify(client, never()).fetchRegionPage(eq(B2), anyString(), anyInt(), anyInt());
    List<Map<String, Object>> failed = limitRows("FAILED");
    assertThat(failed).hasSize(1);
    Map<String, Object> row = failed.get(0);
    assertThat(row.get("ERROR_CODE")).isEqualTo("22");
    assertThat((String) row.get("ERROR_MESSAGE"))
        .startsWith(RANGE_2)
        .contains("LIMITED_NUMBER_OF_SERVICE_REQUESTS_EXCEEDS");
    assertThat(row.get("RETRY_COUNT")).isEqualTo(0);
  }

  // 07.6-5 ①
  @Test
  void 실패한_뒤_다시_실행하면_처음_구간부터_다시_받는다() {
    // Given
    when(client.fetchRegionPage(eq(B1), eq(W2_FIRST_END), anyInt(), anyInt()))
        .thenThrow(new G2bCallException("2구간 계속 실패", null));
    assertThatThrownBy(() -> loader.load()).isInstanceOf(G2bCallException.class);
    when(client.fetchRegionPage(eq(B1), eq(W2_FIRST_END), eq(1), anyInt())).thenReturn(EMPTY);
    clearInvocations(client);

    // When
    loader.load();

    // Then
    verifyWindowsInOrder();
    verifyCallCount(16);
    assertThat(logCount("BID_LIMIT", "SUCCESS")).isEqualTo(1);
  }

  // 07.6-5 ②
  @Test
  void 실패한_뒤_다시_실행해도_제한_행_수는_늘지_않는다() {
    // Given: 첫 구간만 저장된 상태에서 실패
    when(client.fetchRegionPage(eq(B1), eq(W2_FIRST_END), anyInt(), anyInt()))
        .thenThrow(new G2bCallException("2구간 계속 실패", null));
    assertThatThrownBy(() -> loader.load()).isInstanceOf(G2bCallException.class);
    int afterFailure = limitRowCount();
    when(client.fetchRegionPage(eq(B1), eq(W2_FIRST_END), eq(1), anyInt())).thenReturn(EMPTY);

    // When
    loader.load();

    // Then
    assertThat(afterFailure).isPositive();
    assertThat(limitRowCount()).isEqualTo(afterFailure);
  }

  // 07.6-6
  @Test
  void RUNNING_쓰기가_DB_예외면_같은_예외를_던지고_Client를_부르지_않는다() {
    // Given
    DataAccessException failure = new DataIntegrityViolationException("이력 시작 실패");
    doThrow(failure).when(collectLogMapper).insertRunning(any());

    // When / Then
    assertThatThrownBy(() -> loader.load()).isSameAs(failure);
    verifyNoClientCall();
    assertThat(logCount()).isZero();
  }
}
