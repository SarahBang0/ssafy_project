package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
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

/** FR-DATA-07.5 제한 한 회차 실행. 가짜 Client(docs/samples) + H2 + 고정 시계(KST). 커밋하므로 앞뒤로 지운다. */
@SpringBootTest
@ExtendWith(OutputCaptureExtension.class)
class LimitCollectRoundTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final ZoneId UTC = ZoneId.of("UTC");
  private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 5, 14, 0);
  private static final LocalDateTime RANGE_START = LocalDateTime.of(2026, 12, 5, 11, 30);
  private static final String BGN = "202612051130";
  private static final String END = "202612051400";

  static class MutableClock extends Clock {
    private Instant now;
    private ZoneId zone = KST;

    void setKst(LocalDateTime kst) {
      this.now = kst.atZone(KST).toInstant();
      this.zone = KST;
    }

    void setUtc(LocalDateTime utc) {
      this.now = utc.atZone(UTC).toInstant();
      this.zone = UTC;
    }

    @Override
    public ZoneId getZone() {
      return zone;
    }

    @Override
    public Clock withZone(ZoneId newZone) {
      return Clock.fixed(now, newZone);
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

  @Autowired LimitCollectRound round;
  @Autowired MutableClock clock;
  @Autowired DataSource dataSource;
  @MockitoBean G2bLimitClient client;
  @MockitoBean G2bRetrySleeper sleeper;
  @MockitoSpyBean CollectLogMapper collectLogMapper;
  @MockitoSpyBean LimitSaver saver;

  JdbcTemplate jdbc;

  @BeforeEach
  void setUp() {
    jdbc = new JdbcTemplate(dataSource);
    clean();
    clock.setKst(NOW);
    LimitSampleFixture.stub(client);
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

  private void givenLastSuccess() {
    insertLog("BID_LIMIT", "SUCCESS", LocalDateTime.of(2026, 12, 5, 12, 0));
  }

  private int count(String table) {
    return jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
  }

  private int limitRowCount() {
    return count("bid_region_limit") + count("bid_license_limit");
  }

  private List<Map<String, Object>> rowsOf(String status) {
    return jdbc.queryForList(
        "SELECT * FROM collect_log WHERE job_type = 'BID_LIMIT' AND status = ? AND range_end = ?"
            + " ORDER BY id",
        status,
        NOW);
  }

  private static LocalDateTime time(Map<String, Object> row, String column) {
    Timestamp t = (Timestamp) row.get(column);
    return t == null ? null : t.toLocalDateTime();
  }

  /** 면허 1쪽의 첫 용역 행 이름을 301자로 바꾼 페이지 (저장 때 DB 예외). */
  private static G2bLimitPage licensePageWithTooLongName() {
    G2bLimitPage page = LimitSampleFixture.licensePage(1);
    List<Map<String, String>> items = new ArrayList<>();
    boolean replaced = false;
    for (Map<String, String> item : page.items()) {
      Map<String, String> copy = new LinkedHashMap<>(item);
      String division = copy.get("bsnsDivNm");
      if (!replaced && division != null && "용역".equals(division.strip())) {
        copy.put("lcnsLmtNm", "가".repeat(301));
        replaced = true;
      }
      items.add(copy);
    }
    return new G2bLimitPage(
        page.resultCode(), page.totalCount(), page.pageNo(), page.numOfRows(), items);
  }

  /** 지역 1쪽 끝에 첫 용역 행을 공고번호만 비워 하나 더 붙인 페이지 (저장 때 건너뜀 1). */
  private static G2bLimitPage regionPageWithBlankBidNo() {
    G2bLimitPage page = LimitSampleFixture.regionPage(1);
    List<Map<String, String>> items = new ArrayList<>(page.items());
    for (Map<String, String> item : page.items()) {
      String division = item.get("bsnsDivNm");
      if (division != null && "용역".equals(division.strip())) {
        Map<String, String> copy = new LinkedHashMap<>(item);
        copy.put("bidNtceNo", "");
        items.add(copy);
        break;
      }
    }
    return new G2bLimitPage(
        page.resultCode(), page.totalCount(), page.pageNo(), page.numOfRows(), items);
  }

  // 07.5-1 ①
  @Test
  void 정상_회차는_Client를_부를_때_이미_RUNNING_행이_있고_같은_행이_SUCCESS로_끝난다() {
    // Given
    givenLastSuccess();
    AtomicReference<List<Map<String, Object>>> seen = new AtomicReference<>();
    when(client.fetchRegionPage(anyString(), anyString(), eq(1), anyInt()))
        .thenAnswer(
            inv -> {
              seen.set(
                  jdbc.queryForList(
                      "SELECT * FROM collect_log WHERE job_type = 'BID_LIMIT' AND range_end = ?",
                      NOW));
              clock.setKst(LocalDateTime.of(2026, 12, 5, 14, 0, 45));
              return LimitSampleFixture.regionPage(1);
            });

    // When
    round.runOnce();

    // Then
    List<Map<String, Object>> running = seen.get();
    assertThat(running).hasSize(1);
    assertThat(running.get(0).get("STATUS")).isEqualTo("RUNNING");
    assertThat(time(running.get(0), "RANGE_START")).isEqualTo(RANGE_START);
    assertThat(time(running.get(0), "STARTED_AT")).isEqualTo(NOW);
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "SELECT * FROM collect_log WHERE job_type = 'BID_LIMIT' AND range_end = ?", NOW);
    assertThat(rows).hasSize(1);
    Map<String, Object> row = rows.get(0);
    assertThat(row.get("ID")).isEqualTo(running.get(0).get("ID"));
    assertThat(row.get("STATUS")).isEqualTo("SUCCESS");
    assertThat(row.get("INSERTED_COUNT")).isEqualTo(504);
    assertThat(row.get("UPDATED_COUNT")).isEqualTo(0);
    assertThat(row.get("FAILED_COUNT")).isEqualTo(0);
    assertThat(row.get("RETRY_COUNT")).isEqualTo(0);
    assertThat(row.get("ERROR_CODE")).isNull();
    assertThat(time(row, "FINISHED_AT")).isEqualTo(LocalDateTime.of(2026, 12, 5, 14, 0, 45));
  }

  // 07.5-1 ②
  @Test
  void 빈_응답이어도_SUCCESS_0건으로_끝난다() {
    // Given
    givenLastSuccess();
    LimitSampleFixture.stubEmpty(client);

    // When
    round.runOnce();

    // Then
    List<Map<String, Object>> success = rowsOf("SUCCESS");
    assertThat(success).hasSize(1);
    assertThat(success.get(0).get("INSERTED_COUNT")).isEqualTo(0);
    assertThat(success.get(0).get("UPDATED_COUNT")).isEqualTo(0);
    assertThat(success.get(0).get("FAILED_COUNT")).isEqualTo(0);
    assertThat(limitRowCount()).isZero();
  }

  // 07.5-2 ①
  @Test
  void 시스템_시간대가_UTC여도_구간은_KST_11시30분부터_14시다() {
    // Given: 05:00Z = 14:00 KST
    givenLastSuccess();
    clock.setUtc(LocalDateTime.of(2026, 12, 5, 5, 0));

    // When
    round.runOnce();

    // Then
    verify(client).fetchRegionPage(BGN, END, 1, 999);
    verify(client).fetchLicensePage(BGN, END, 1, 999);
  }

  // 07.5-2 ②
  @Test
  void 마지막_끝에서_30분_뺀_시작이_지금이라_구간이_비면_Client를_부르지_않는다() {
    // Given: 마지막 끝 14:30 -> 시작 14:00 = 지금
    insertLog("BID_LIMIT", "SUCCESS", LocalDateTime.of(2026, 12, 5, 14, 30));

    // When
    round.runOnce();

    // Then
    verify(client, never()).fetchRegionPage(anyString(), anyString(), anyInt(), anyInt());
    verify(client, never()).fetchLicensePage(anyString(), anyString(), anyInt(), anyInt());
    assertThat(count("collect_log")).isEqualTo(1);
  }

  // 07.5-2 ③
  @Test
  void BID와_PRE_SPEC_SUCCESS만_있으면_Client를_부르지_않고_이력도_쓰지_않고_WARN을_남긴다(CapturedOutput output) {
    // Given
    insertLog("BID", "SUCCESS", LocalDateTime.of(2026, 12, 5, 12, 0));
    insertLog("PRE_SPEC", "SUCCESS", LocalDateTime.of(2026, 12, 5, 12, 0));

    // When
    round.runOnce();

    // Then
    verify(client, never()).fetchRegionPage(anyString(), anyString(), anyInt(), anyInt());
    verify(client, never()).fetchLicensePage(anyString(), anyString(), anyInt(), anyInt());
    assertThat(count("collect_log")).isEqualTo(2);
    assertThat(output.getAll()).contains("WARN");
  }

  // 07.5-3 ①
  @Test
  void 면허_호출이_4번_모두_실패하면_같은_예외를_던지고_제한_행을_저장하지_않는다() {
    // Given: 지역은 받고 면허만 실패
    givenLastSuccess();
    G2bCallException e1 = new G2bCallException("첫째 실패", null);
    G2bCallException e2 = new G2bCallException("둘째 실패", null);
    G2bCallException e3 = new G2bCallException("셋째 실패", null);
    G2bCallException e4 = new G2bCallException("넷째 실패", null);
    when(client.fetchLicensePage(anyString(), anyString(), anyInt(), anyInt()))
        .thenThrow(e1, e2, e3, e4);

    // When / Then
    assertThatThrownBy(() -> round.runOnce()).isSameAs(e4);
    assertThat(limitRowCount()).isZero();
  }

  // 07.5-3 ②
  @Test
  void 면허_호출_실패는_FAILED_행에_재시도_3_오류코드_없음_건수_0과_마지막_메시지가_남는다() {
    // Given
    givenLastSuccess();
    when(client.fetchLicensePage(anyString(), anyString(), anyInt(), anyInt()))
        .thenThrow(
            new G2bCallException("첫째 실패", null),
            new G2bCallException("둘째 실패", null),
            new G2bCallException("셋째 실패", null),
            new G2bCallException("넷째 실패", null));

    // When
    assertThatThrownBy(() -> round.runOnce()).isInstanceOf(G2bCallException.class);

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
    assertThat(rowsOf("SUCCESS")).isEmpty();
  }

  // 07.5-3 ③
  @Test
  void 면허_호출이_실패한_뒤_다음_회차는_같은_12시에서_시작해_다시_받는다() {
    // Given
    givenLastSuccess();
    when(client.fetchLicensePage(anyString(), anyString(), anyInt(), anyInt()))
        .thenThrow(
            new G2bCallException("실패1", null),
            new G2bCallException("실패2", null),
            new G2bCallException("실패3", null),
            new G2bCallException("실패4", null))
        .thenReturn(LimitSampleFixture.licensePage(1), LimitSampleFixture.licensePage(2));
    assertThatThrownBy(() -> round.runOnce()).isInstanceOf(G2bCallException.class);

    // When
    round.runOnce();

    // Then: 두 회차 모두 11:30~14:00으로 지역 1쪽을 받는다
    verify(client, times(2)).fetchRegionPage(BGN, END, 1, 999);
  }

  // 07.5-4 ①
  @Test
  void 한도초과_22면_호출_1번에_FAILED_행에_코드_22가_남고_재시도는_0이다() {
    // Given
    givenLastSuccess();
    G2bApiException quota = new G2bApiException("22", "LIMITED_NUMBER_OF_SERVICE_REQUESTS_EXCEEDS");
    when(client.fetchRegionPage(anyString(), anyString(), anyInt(), anyInt())).thenThrow(quota);

    // When / Then
    assertThatThrownBy(() -> round.runOnce()).isSameAs(quota);
    verify(client, times(1)).fetchRegionPage(anyString(), anyString(), anyInt(), anyInt());
    verify(client, never()).fetchLicensePage(anyString(), anyString(), anyInt(), anyInt());
    List<Map<String, Object>> failed = rowsOf("FAILED");
    assertThat(failed).hasSize(1);
    Map<String, Object> row = failed.get(0);
    assertThat(row.get("ERROR_CODE")).isEqualTo("22");
    assertThat(row.get("ERROR_MESSAGE")).isEqualTo("LIMITED_NUMBER_OF_SERVICE_REQUESTS_EXCEEDS");
    assertThat(row.get("RETRY_COUNT")).isEqualTo(0);
    assertThat(limitRowCount()).isZero();
  }

  // 07.5-4 ②
  @Test
  void 저장_중_DB_예외가_나면_FAILED_건수_0이고_제한_행은_하나도_남지_않는다() {
    // Given: 지역 저장 뒤 면허 이름이 너무 길어 DB 오류 (한 트랜잭션이라 지역도 되돌아간다)
    givenLastSuccess();
    when(client.fetchLicensePage(anyString(), anyString(), eq(1), anyInt()))
        .thenReturn(licensePageWithTooLongName());

    // When / Then
    assertThatThrownBy(() -> round.runOnce()).isInstanceOf(DataAccessException.class);
    List<Map<String, Object>> failed = rowsOf("FAILED");
    assertThat(failed).hasSize(1);
    Map<String, Object> row = failed.get(0);
    assertThat(row.get("INSERTED_COUNT")).isEqualTo(0);
    assertThat(row.get("UPDATED_COUNT")).isEqualTo(0);
    assertThat(row.get("FAILED_COUNT")).isEqualTo(0);
    assertThat(row.get("ERROR_CODE")).isNull();
    assertThat(limitRowCount()).isZero();
  }

  // 07.5-5 ①
  @Test
  void RUNNING_쓰기가_DB_예외면_같은_예외를_던지고_Client를_부르지_않는다() {
    // Given
    givenLastSuccess();
    DataAccessException failure = new DataIntegrityViolationException("이력 시작 실패");
    doThrow(failure).when(collectLogMapper).insertRunning(any());

    // When / Then
    assertThatThrownBy(() -> round.runOnce()).isSameAs(failure);
    verify(client, never()).fetchRegionPage(anyString(), anyString(), anyInt(), anyInt());
    verify(client, never()).fetchLicensePage(anyString(), anyString(), anyInt(), anyInt());
    assertThat(count("collect_log")).isEqualTo(1);
  }

  // 07.5-5 ②
  @Test
  void SUCCESS로_바꾸는_UPDATE가_DB_예외면_구간을_ERROR로_남기고_같은_예외를_던지며_행은_RUNNING으로_남는다(
      CapturedOutput output) {
    // Given
    givenLastSuccess();
    DataAccessException failure = new DataIntegrityViolationException("이력 갱신 실패");
    doThrow(failure)
        .when(collectLogMapper)
        .updateSuccess(anyLong(), anyInt(), anyInt(), anyInt(), anyInt(), any());

    // When / Then
    assertThatThrownBy(() -> round.runOnce()).isSameAs(failure);
    assertThat(output.getAll().lines())
        .anyMatch(line -> line.contains("ERROR") && line.contains(BGN) && line.contains("SUCCESS"));
    assertThat(rowsOf("RUNNING")).hasSize(1);
    assertThat(rowsOf("FAILED")).isEmpty();
    assertThat(rowsOf("SUCCESS")).isEmpty();
  }

  // 07.5-5 ③
  @Test
  void FAILED로_바꾸는_UPDATE도_DB_예외면_원래_예외를_던지고_기록_예외는_suppressed로_붙는다(CapturedOutput output) {
    // Given
    givenLastSuccess();
    G2bApiException quota = new G2bApiException("22", "LIMITED_NUMBER_OF_SERVICE_REQUESTS_EXCEEDS");
    when(client.fetchRegionPage(anyString(), anyString(), anyInt(), anyInt())).thenThrow(quota);
    DataAccessException recordFailure = new DataIntegrityViolationException("이력 실패 기록 실패");
    doThrow(recordFailure)
        .when(collectLogMapper)
        .updateFailed(anyLong(), any(), any(), anyInt(), anyInt(), anyInt(), anyInt(), any());

    // When / Then
    assertThatThrownBy(() -> round.runOnce()).isSameAs(quota);
    assertThat(quota.getSuppressed()).contains(recordFailure);
    assertThat(output.getAll().lines())
        .anyMatch(line -> line.contains("ERROR") && line.contains(BGN));
    assertThat(rowsOf("RUNNING")).hasSize(1);
    assertThat(rowsOf("FAILED")).isEmpty();
  }

  // 07.5-5 ④
  @Test
  void 메시지_없는_예외로_실패하면_error_message에_클래스_짧은_이름이_남는다() {
    // Given
    givenLastSuccess();
    NullPointerException failure = new NullPointerException();
    doThrow(failure).when(saver).save(any());

    // When / Then
    assertThatThrownBy(() -> round.runOnce()).isSameAs(failure);
    List<Map<String, Object>> failed = rowsOf("FAILED");
    assertThat(failed).hasSize(1);
    assertThat(failed.get(0).get("ERROR_CODE")).isNull();
    assertThat(failed.get(0).get("ERROR_MESSAGE")).isEqualTo("NullPointerException");
  }

  // 07.5-6 ①
  @Test
  void 같은_응답으로_두_번_실행하면_이력_SUCCESS_행이_둘이고_두번째_신규_변경은_0이다() {
    // Given
    givenLastSuccess();
    round.runOnce();

    // When
    round.runOnce();

    // Then
    List<Map<String, Object>> success = rowsOf("SUCCESS");
    assertThat(success).hasSize(2);
    assertThat(success.get(0).get("INSERTED_COUNT")).isEqualTo(504);
    assertThat(success.get(1).get("INSERTED_COUNT")).isEqualTo(0);
    assertThat(success.get(1).get("UPDATED_COUNT")).isEqualTo(0);
  }

  // 07.5-6 ②
  @Test
  void 같은_응답으로_두_번_실행해도_제한_행_수는_같다() {
    // Given
    givenLastSuccess();
    round.runOnce();
    int first = limitRowCount();

    // When
    round.runOnce();

    // Then
    assertThat(first).isEqualTo(424 + 722);
    assertThat(limitRowCount()).isEqualTo(first);
  }

  // 07.5-1 ③ (예진 #725 리뷰 참고 2)
  @Test
  void 바뀐_차수_하나와_공고번호_빈_행_하나가_오면_SUCCESS_행에_변경_1_건너뜀_1이_남는다() {
    // Given
    givenLastSuccess();
    round.runOnce();
    Map<String, Object> first =
        jdbc.queryForMap("SELECT bid_no, bid_ord FROM bid_region_limit ORDER BY id LIMIT 1");
    jdbc.update(
        "UPDATE bid_region_limit SET region_name = '바뀌기 전' WHERE bid_no = ? AND bid_ord = ?"
            + " AND limit_no = (SELECT MIN(limit_no) FROM bid_region_limit WHERE bid_no = ?"
            + " AND bid_ord = ?)",
        first.get("BID_NO"),
        first.get("BID_ORD"),
        first.get("BID_NO"),
        first.get("BID_ORD"));
    when(client.fetchRegionPage(anyString(), anyString(), eq(1), anyInt()))
        .thenReturn(regionPageWithBlankBidNo());

    // When
    round.runOnce();

    // Then
    List<Map<String, Object>> success = rowsOf("SUCCESS");
    assertThat(success).hasSize(2);
    assertThat(success.get(1).get("INSERTED_COUNT")).isEqualTo(0);
    assertThat(success.get(1).get("UPDATED_COUNT")).isEqualTo(1);
    assertThat(success.get(1).get("FAILED_COUNT")).isEqualTo(1);
  }
}
