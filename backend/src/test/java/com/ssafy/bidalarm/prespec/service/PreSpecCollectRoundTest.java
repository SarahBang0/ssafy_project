package com.ssafy.bidalarm.prespec.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.bidalarm.bid.mapper.CollectLogMapper;
import com.ssafy.bidalarm.bid.scheduler.BidCollectScheduler;
import com.ssafy.bidalarm.bid.service.BidCollectRound;
import com.ssafy.bidalarm.global.client.G2bApiException;
import com.ssafy.bidalarm.global.client.G2bBidClient;
import com.ssafy.bidalarm.global.client.G2bBidPage;
import com.ssafy.bidalarm.global.client.G2bCallException;
import com.ssafy.bidalarm.global.client.G2bPreSpec;
import com.ssafy.bidalarm.global.client.G2bPreSpecClient;
import com.ssafy.bidalarm.global.client.G2bPreSpecPage;
import com.ssafy.bidalarm.global.client.G2bRetrySleeper;
import com.ssafy.bidalarm.prespec.scheduler.PreSpecCollectScheduler;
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

/** FR-DATA-09.5 사전규격 한 회차 실행. 가짜 Client(docs/samples) + H2 + 고정 시계. */
@SpringBootTest
@ExtendWith(OutputCaptureExtension.class)
class PreSpecCollectRoundTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final ZoneId UTC = ZoneId.of("UTC");
  private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 2, 14, 0);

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

  @Autowired PreSpecCollectRound round;
  @Autowired MutableClock clock;
  @Autowired DataSource dataSource;
  @MockitoBean G2bPreSpecClient client;
  @MockitoBean G2bRetrySleeper sleeper;
  @MockitoBean G2bBidClient bidClient;
  @MockitoSpyBean CollectLogMapper collectLogMapper;
  @MockitoSpyBean PreSpecSaver saver;
  @Autowired BidCollectRound bidRound;

  JdbcTemplate jdbc;

  @BeforeEach
  void setUp() {
    jdbc = new JdbcTemplate(dataSource);
    clean();
    clock.setKst(NOW);
    when(client.fetchPage(anyString(), anyString(), anyInt(), anyInt()))
        .thenReturn(PreSpecSampleFixture.samplePage());
  }

  /** 커밋하는 테스트라 같은 H2를 쓰는 다른 테스트에 행을 남기지 않는다. */
  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    for (String no : PreSpecSampleFixture.numbers()) {
      jdbc.update("DELETE FROM pre_spec WHERE pre_spec_no = ?", no);
    }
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

  private int logCount() {
    return jdbc.queryForObject("SELECT COUNT(*) FROM collect_log", Integer.class);
  }

  private int preSpecCount() {
    int count = 0;
    for (String no : PreSpecSampleFixture.numbers()) {
      count +=
          jdbc.queryForObject(
              "SELECT COUNT(*) FROM pre_spec WHERE pre_spec_no = ?", Integer.class, no);
    }
    return count;
  }

  private int preSpecSuccessCount(LocalDateTime start, LocalDateTime end) {
    return jdbc.queryForObject(
        "SELECT COUNT(*) FROM collect_log WHERE job_type = 'PRE_SPEC' AND status = 'SUCCESS'"
            + " AND range_start = ? AND range_end = ?",
        Integer.class,
        start,
        end);
  }

  // 케이스 1
  @Test
  void 정상_회차는_지금_7일전부터_Client를_부르고_저장_뒤_PRE_SPEC_SUCCESS_행을_쓴다() {
    // Given
    insertLog("PRE_SPEC", "SUCCESS", LocalDateTime.of(2026, 12, 2, 12, 0));

    // When
    round.runOnce();

    // Then
    verify(client).fetchPage("202611251400", "202612021400", 1, 999);
    assertThat(preSpecCount()).isEqualTo(10);
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "SELECT * FROM collect_log WHERE range_end = ?", LocalDateTime.of(2026, 12, 2, 14, 0));
    assertThat(rows).hasSize(1);
    Map<String, Object> row = rows.get(0);
    assertThat(row.get("JOB_TYPE")).isEqualTo("PRE_SPEC");
    assertThat(row.get("STATUS")).isEqualTo("SUCCESS");
    assertThat(((Timestamp) row.get("RANGE_START")).toLocalDateTime())
        .isEqualTo(LocalDateTime.of(2026, 11, 25, 14, 0));
    assertThat(((Timestamp) row.get("STARTED_AT")).toLocalDateTime()).isEqualTo(NOW);
    assertThat(((Timestamp) row.get("FINISHED_AT")).toLocalDateTime()).isEqualTo(NOW);
    assertThat(row.get("ERROR_CODE")).isNull();
    assertThat(row.get("ERROR_MESSAGE")).isNull();
    assertThat(((Number) row.get("INSERTED_COUNT")).intValue()).isEqualTo(10);
    assertThat(((Number) row.get("UPDATED_COUNT")).intValue()).isZero();
    assertThat(((Number) row.get("FAILED_COUNT")).intValue()).isZero();
    assertThat(logCount()).isEqualTo(2);
  }

  // 케이스 2
  @Test
  void 마지막_끝이_7일보다_오래됐으면_끝_30분_전부터_받는다() {
    // Given
    insertLog("PRE_SPEC", "SUCCESS", LocalDateTime.of(2026, 11, 20, 10, 0));

    // When
    round.runOnce();

    // Then
    verify(client).fetchPage("202611200930", "202612021400", 1, 999);
  }

  // 케이스 3
  @Test
  void 마지막_끝이_한참_전이면_31일씩_끊어_회차를_거듭하다_7일_보정_구간에_닿는다() {
    // Given
    insertLog("PRE_SPEC", "SUCCESS", LocalDateTime.of(2026, 10, 1, 10, 0));

    // When
    round.runOnce();
    round.runOnce();
    round.runOnce();

    // Then
    InOrder order = inOrder(client);
    order.verify(client).fetchPage("202610010930", "202611010930", 1, 999);
    order.verify(client).fetchPage("202611010900", "202612020900", 1, 999);
    order.verify(client).fetchPage("202611251400", "202612021400", 1, 999);
    assertThat(
            preSpecSuccessCount(
                LocalDateTime.of(2026, 10, 1, 9, 30), LocalDateTime.of(2026, 11, 1, 9, 30)))
        .isEqualTo(1);
    assertThat(
            preSpecSuccessCount(
                LocalDateTime.of(2026, 11, 1, 9, 0), LocalDateTime.of(2026, 12, 2, 9, 0)))
        .isEqualTo(1);
  }

  // 케이스 4
  @Test
  void 마지막_성공은_PRE_SPEC_SUCCESS만_보고_BID_SUCCESS와_FAILED_RUNNING은_무시한다() {
    // Given
    insertLog("PRE_SPEC", "SUCCESS", LocalDateTime.of(2026, 12, 2, 12, 0));
    insertLog("BID", "SUCCESS", LocalDateTime.of(2026, 12, 2, 13, 0));
    insertLog("PRE_SPEC", "FAILED", LocalDateTime.of(2026, 12, 2, 13, 30));
    insertLog("PRE_SPEC", "RUNNING", LocalDateTime.of(2026, 12, 2, 13, 45));

    // When
    round.runOnce();

    // Then
    verify(client).fetchPage("202611251400", "202612021400", 1, 999);
  }

  // 케이스 5
  @Test
  void 같은_구간을_두_번_실행해도_pre_spec_행_수가_같다() {
    // Given
    insertLog("PRE_SPEC", "SUCCESS", LocalDateTime.of(2026, 12, 2, 12, 0));
    round.runOnce();
    int first = preSpecCount();

    // When
    round.runOnce();

    // Then
    assertThat(first).isEqualTo(10);
    assertThat(preSpecCount()).isEqualTo(first);
  }

  // 케이스 6
  @Test
  void 시계가_UTC여도_KST로_구간을_계산한다() {
    // Given: 05:00Z = 14:00 KST
    insertLog("PRE_SPEC", "SUCCESS", LocalDateTime.of(2026, 12, 2, 12, 0));
    clock.setUtc(LocalDateTime.of(2026, 12, 2, 5, 0));

    // When
    round.runOnce();

    // Then
    verify(client).fetchPage("202611251400", "202612021400", 1, 999);
  }

  // 케이스 7
  @Test
  void PRE_SPEC_이력이_없으면_Client를_부르지_않고_collect_log에_쓰지_않고_WARN을_남긴다(CapturedOutput output) {
    // Given: BID SUCCESS만 있음
    insertLog("BID", "SUCCESS", LocalDateTime.of(2026, 12, 2, 12, 0));

    // When
    round.runOnce();

    // Then
    verify(client, never()).fetchPage(anyString(), anyString(), anyInt(), anyInt());
    assertThat(logCount()).isEqualTo(1);
    assertThat(output.getAll()).contains("WARN");
  }

  // 케이스 8
  @Test
  void Client가_예외를_던지면_그대로_나가고_SUCCESS를_쓰지_않고_구간을_로그에_남기며_다음_회차는_같은_구간이다(CapturedOutput output) {
    // Given
    insertLog("PRE_SPEC", "SUCCESS", LocalDateTime.of(2026, 12, 2, 12, 0));
    G2bCallException failure = new G2bCallException("조달청 호출 실패", null);
    when(client.fetchPage(anyString(), anyString(), anyInt(), anyInt())).thenThrow(failure);

    // When / Then
    assertThatThrownBy(() -> round.runOnce()).isSameAs(failure);
    assertThat(
            preSpecSuccessCount(
                LocalDateTime.of(2026, 11, 25, 14, 0), LocalDateTime.of(2026, 12, 2, 14, 0)))
        .isZero();
    assertThat(output.getAll()).contains("ERROR").contains("202611251400");
    assertThatThrownBy(() -> round.runOnce()).isSameAs(failure);
    verify(client, times(8)).fetchPage("202611251400", "202612021400", 1, 999);
  }

  // ---- FR-DATA-05.7 사전규격 정기 회차 이력 ----

  private static final LocalDateTime RANGE_START = LocalDateTime.of(2026, 11, 25, 14, 0);
  private static final LocalDateTime RANGE_END = NOW;
  private static final LocalDateTime AT_20 = LocalDateTime.of(2026, 12, 2, 14, 0, 20);

  private void givenLastSuccessAndClock() {
    insertLog("PRE_SPEC", "SUCCESS", LocalDateTime.of(2026, 12, 2, 12, 0));
    clock.setKst(AT_20);
  }

  private List<Map<String, Object>> rowsOf(String status) {
    return rowsOf("PRE_SPEC", status);
  }

  private List<Map<String, Object>> rowsOf(String jobType, String status) {
    return jdbc.queryForList(
        "SELECT * FROM collect_log WHERE job_type = ? AND status = ? AND range_end = ?"
            + " ORDER BY id",
        jobType,
        status,
        RANGE_END);
  }

  private static LocalDateTime time(Map<String, Object> row, String column) {
    Timestamp t = (Timestamp) row.get(column);
    return t == null ? null : t.toLocalDateTime();
  }

  /** 샘플 10건 중 앞의 changed개는 사업명을 바꾸고, 그 다음 1개는 사업명 원천 필드를 뺀 페이지. */
  private static G2bPreSpecPage changedPage(int changed) {
    List<G2bPreSpec> items = PreSpecSampleFixture.samplePage().items();
    List<G2bPreSpec> result = new ArrayList<>();
    for (int i = 0; i < items.size(); i++) {
      Map<String, String> fields = new LinkedHashMap<>(items.get(i).fields());
      if (i < changed) {
        fields.put("prdctClsfcNoNm", "바뀐 사업명 " + i);
      } else if (i == changed) {
        fields.remove("prdctClsfcNoNm");
      }
      result.add(new G2bPreSpec(fields, items.get(i).rawJson()));
    }
    return new G2bPreSpecPage("00", result.size(), 1, 999, result);
  }

  /** 샘플 10건 중 마지막 건의 사업명을 바꾼 페이지. */
  private static G2bPreSpecPage lastTitleReplaced(String title) {
    G2bPreSpecPage page = PreSpecSampleFixture.samplePage();
    List<G2bPreSpec> items = new ArrayList<>(page.items());
    int last = items.size() - 1;
    Map<String, String> fields = new LinkedHashMap<>(items.get(last).fields());
    fields.put("prdctClsfcNoNm", title);
    items.set(last, new G2bPreSpec(fields, items.get(last).rawJson()));
    return new G2bPreSpecPage(
        page.resultCode(), page.totalCount(), page.pageNo(), page.numOfRows(), items);
  }

  // 05.7-1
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
                      "SELECT * FROM collect_log WHERE job_type = 'PRE_SPEC' AND range_end = ?",
                      RANGE_END));
              clock.setKst(LocalDateTime.of(2026, 12, 2, 14, 0, 45));
              return PreSpecSampleFixture.samplePage();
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
            "SELECT * FROM collect_log WHERE job_type = 'PRE_SPEC' AND range_end = ?", RANGE_END);
    assertThat(rows).hasSize(1);
    Map<String, Object> row = rows.get(0);
    assertThat(row.get("ID")).isEqualTo(running.get(0).get("ID"));
    assertThat(row.get("STATUS")).isEqualTo("SUCCESS");
    assertThat(row.get("INSERTED_COUNT")).isEqualTo(10);
    assertThat(row.get("UPDATED_COUNT")).isEqualTo(0);
    assertThat(row.get("FAILED_COUNT")).isEqualTo(0);
    assertThat(row.get("RETRY_COUNT")).isEqualTo(0);
    assertThat(time(row, "FINISHED_AT")).isEqualTo(LocalDateTime.of(2026, 12, 2, 14, 0, 45));
  }

  // 05.7-2
  @Test
  void 같은_시각에_세_번_돌리면_SUCCESS_행이_셋이고_신규는_10_0_0이다() {
    // Given
    insertLog("PRE_SPEC", "SUCCESS", LocalDateTime.of(2026, 12, 2, 12, 0));
    when(client.fetchPage(anyString(), anyString(), anyInt(), anyInt()))
        .thenReturn(
            PreSpecSampleFixture.samplePage(),
            PreSpecSampleFixture.samplePage(),
            new G2bPreSpecPage("00", 0, 1, 999, List.of()));

    // When
    round.runOnce();
    round.runOnce();
    round.runOnce();

    // Then
    List<Map<String, Object>> rows = rowsOf("SUCCESS");
    assertThat(rows).hasSize(3);
    assertThat(rows.get(0).get("INSERTED_COUNT")).isEqualTo(10);
    assertThat(rows.get(1).get("INSERTED_COUNT")).isEqualTo(0);
    assertThat(rows.get(2).get("INSERTED_COUNT")).isEqualTo(0);
    for (Map<String, Object> row : rows) {
      assertThat(row.get("UPDATED_COUNT")).isEqualTo(0);
      assertThat(time(row, "FINISHED_AT")).isNotNull();
    }
    assertThat(preSpecCount()).isEqualTo(10);
  }

  // 05.7-3
  @Test
  void 재시도_3번_뒤_성공하면_변경_2건_실패_1건_재시도_3이_SUCCESS_행에_남는다() {
    // Given: 14:00 회차로 사전규격 10건을 먼저 저장
    insertLog("PRE_SPEC", "SUCCESS", LocalDateTime.of(2026, 12, 2, 12, 0));
    round.runOnce();
    LocalDateTime second = LocalDateTime.of(2026, 12, 2, 16, 0);
    clock.setKst(second);
    when(client.fetchPage(anyString(), anyString(), anyInt(), anyInt()))
        .thenThrow(
            new G2bCallException("실패1", null),
            new G2bCallException("실패2", null),
            new G2bCallException("실패3", null))
        .thenReturn(changedPage(2));

    // When
    round.runOnce();

    // Then
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "SELECT * FROM collect_log WHERE job_type = 'PRE_SPEC' AND range_end = ?", second);
    assertThat(rows).hasSize(1);
    Map<String, Object> row = rows.get(0);
    assertThat(row.get("STATUS")).isEqualTo("SUCCESS");
    assertThat(time(row, "RANGE_START")).isEqualTo(LocalDateTime.of(2026, 11, 25, 16, 0));
    assertThat(row.get("INSERTED_COUNT")).isEqualTo(0);
    assertThat(row.get("UPDATED_COUNT")).isEqualTo(2);
    assertThat(row.get("FAILED_COUNT")).isEqualTo(1);
    assertThat(row.get("RETRY_COUNT")).isEqualTo(3);
    assertThat(preSpecCount()).isEqualTo(10);
  }

  // 05.7-4
  @Test
  void 호출_예외가_4번_이어지면_FAILED_행에_재시도_3과_마지막_메시지가_남고_다음_회차는_같은_구간부터() {
    // Given
    insertLog("PRE_SPEC", "SUCCESS", LocalDateTime.of(2026, 11, 20, 10, 0));
    G2bCallException e1 = new G2bCallException("첫째 실패", null);
    G2bCallException e2 = new G2bCallException("둘째 실패", null);
    G2bCallException e3 = new G2bCallException("셋째 실패", null);
    G2bCallException e4 = new G2bCallException("넷째 실패", null);
    when(client.fetchPage(anyString(), anyString(), anyInt(), anyInt()))
        .thenThrow(e1, e2, e3, e4)
        .thenReturn(PreSpecSampleFixture.samplePage());

    // When
    assertThatThrownBy(() -> round.runOnce()).isSameAs(e4);

    // Then
    List<Map<String, Object>> failed = rowsOf("FAILED");
    assertThat(failed).hasSize(1);
    Map<String, Object> row = failed.get(0);
    assertThat(time(row, "RANGE_START")).isEqualTo(LocalDateTime.of(2026, 11, 20, 9, 30));
    assertThat(row.get("RETRY_COUNT")).isEqualTo(3);
    assertThat(row.get("ERROR_CODE")).isNull();
    assertThat(row.get("ERROR_MESSAGE")).isEqualTo("넷째 실패");
    assertThat(time(row, "FINISHED_AT")).isEqualTo(NOW);
    assertThat(row.get("INSERTED_COUNT")).isEqualTo(0);
    assertThat(row.get("UPDATED_COUNT")).isEqualTo(0);
    assertThat(row.get("FAILED_COUNT")).isEqualTo(0);
    assertThat(rowsOf("SUCCESS")).isEmpty();
    round.runOnce();
    verify(client, times(5)).fetchPage("202611200930", "202612021400", 1, 999);
  }

  // 05.7-5
  @Test
  void 둘째_쪽에서_한도초과_22가_나면_뒤쪽은_부르지_않고_FAILED_행에_코드_22와_조달청_메시지가_남는다() {
    // Given
    givenLastSuccessAndClock();
    G2bApiException quota = new G2bApiException("22", "LIMITED_NUMBER_OF_SERVICE_REQUESTS_EXCEEDS");
    when(client.fetchPage(anyString(), anyString(), eq(1), anyInt()))
        .thenReturn(
            new G2bPreSpecPage("00", 2000, 1, 999, PreSpecSampleFixture.samplePage().items()));
    when(client.fetchPage(anyString(), anyString(), eq(2), anyInt()))
        .thenAnswer(
            inv -> {
              clock.setKst(LocalDateTime.of(2026, 12, 2, 14, 0, 45));
              throw quota;
            });

    // When / Then
    assertThatThrownBy(() -> round.runOnce()).isSameAs(quota);
    verify(client, times(1)).fetchPage(anyString(), anyString(), eq(1), anyInt());
    verify(client, times(1)).fetchPage(anyString(), anyString(), eq(2), anyInt());
    verify(client, never()).fetchPage(anyString(), anyString(), eq(3), anyInt());
    List<Map<String, Object>> failed = rowsOf("FAILED");
    assertThat(failed).hasSize(1);
    Map<String, Object> row = failed.get(0);
    assertThat(row.get("ERROR_CODE")).isEqualTo("22");
    assertThat(row.get("ERROR_MESSAGE")).isEqualTo("LIMITED_NUMBER_OF_SERVICE_REQUESTS_EXCEEDS");
    assertThat(row.get("RETRY_COUNT")).isEqualTo(0);
    assertThat(time(row, "STARTED_AT")).isEqualTo(AT_20);
    assertThat(time(row, "FINISHED_AT")).isEqualTo(LocalDateTime.of(2026, 12, 2, 14, 0, 45));
    assertThat(preSpecCount()).isZero();
  }

  // 05.7-6a
  @Test
  void 마지막_사전규격의_사업명이_너무_길어_DB_오류가_나면_FAILED_행이_남고_사전규격은_하나도_없다() {
    // Given
    givenLastSuccessAndClock();
    when(client.fetchPage(anyString(), anyString(), anyInt(), anyInt()))
        .thenReturn(lastTitleReplaced("가".repeat(301)));

    // When / Then
    assertThatThrownBy(() -> round.runOnce()).isInstanceOf(DataAccessException.class);
    List<Map<String, Object>> failed = rowsOf("FAILED");
    assertThat(failed).hasSize(1);
    Map<String, Object> row = failed.get(0);
    assertThat(row.get("INSERTED_COUNT")).isEqualTo(0);
    assertThat(row.get("UPDATED_COUNT")).isEqualTo(0);
    assertThat(row.get("FAILED_COUNT")).isEqualTo(0);
    assertThat(row.get("ERROR_CODE")).isNull();
    assertThat(time(row, "FINISHED_AT")).isEqualTo(AT_20);
    assertThat(preSpecCount()).isZero();
  }

  // 05.7-6b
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
    Map<String, Object> row = failed.get(0);
    assertThat(row.get("INSERTED_COUNT")).isEqualTo(0);
    assertThat(row.get("UPDATED_COUNT")).isEqualTo(0);
    assertThat(row.get("FAILED_COUNT")).isEqualTo(0);
    assertThat(row.get("ERROR_CODE")).isNull();
    assertThat(row.get("ERROR_MESSAGE")).isEqualTo("NullPointerException");
    assertThat(time(row, "FINISHED_AT")).isEqualTo(AT_20);
  }

  // 05.7-7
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
        .anyMatch(
            line ->
                line.contains("ERROR")
                    && line.contains("202611251400")
                    && line.contains("SUCCESS"));
    assertThat(rowsOf("RUNNING")).hasSize(1);
    assertThat(rowsOf("FAILED")).isEmpty();
    assertThat(rowsOf("SUCCESS")).isEmpty();
    assertThat(preSpecCount()).isEqualTo(10);
  }

  // 05.7-8
  @Test
  void RUNNING_INSERT가_DB_예외면_같은_예외를_던지고_Client를_부르지_않으며_이력_행이_늘지_않는다() {
    // Given
    givenLastSuccessAndClock();
    DataAccessException failure = new DataIntegrityViolationException("이력 시작 실패");
    doThrow(failure).when(collectLogMapper).insertRunning(any());

    // When / Then
    assertThatThrownBy(() -> round.runOnce()).isSameAs(failure);
    verify(client, never()).fetchPage(anyString(), anyString(), anyInt(), anyInt());
    assertThat(logCount()).isEqualTo(1);
  }

  // 05.7-9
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
    assertThat(output.getAll().lines())
        .anyMatch(line -> line.contains("ERROR") && line.contains("202611251400"));
    assertThat(output.getAll()).contains("이력 실패 기록 실패");
    assertThat(rowsOf("RUNNING")).hasSize(1);
    assertThat(rowsOf("FAILED")).isEmpty();
  }

  private void givenBothLastSuccess() {
    insertLog("BID", "SUCCESS", LocalDateTime.of(2026, 12, 2, 12, 0));
    insertLog("PRE_SPEC", "SUCCESS", LocalDateTime.of(2026, 12, 2, 12, 0));
  }

  // 05.7-10 ①
  @Test
  void 공고가_한도초과_22로_실패해도_사전규격_회차는_SUCCESS로_남는다() {
    // Given
    givenBothLastSuccess();
    when(bidClient.fetchPage(anyString(), anyString(), anyInt(), anyInt()))
        .thenThrow(new G2bApiException("22", "LIMITED_NUMBER_OF_SERVICE_REQUESTS_EXCEEDS"));

    // When
    new BidCollectScheduler(bidRound).run();
    new PreSpecCollectScheduler(round).run();

    // Then
    List<Map<String, Object>> bidFailed = rowsOf("BID", "FAILED");
    assertThat(bidFailed).hasSize(1);
    assertThat(bidFailed.get(0).get("ERROR_CODE")).isEqualTo("22");
    assertThat(bidFailed.get(0).get("RETRY_COUNT")).isEqualTo(0);
    assertThat(rowsOf("BID", "SUCCESS")).isEmpty();
    List<Map<String, Object>> preSuccess = rowsOf("PRE_SPEC", "SUCCESS");
    assertThat(preSuccess).hasSize(1);
    assertThat(preSuccess.get(0).get("INSERTED_COUNT")).isEqualTo(10);
    assertThat(rowsOf("PRE_SPEC", "FAILED")).isEmpty();
  }

  // 05.7-10 ②
  @Test
  void 공고가_호출_예외_4번으로_실패해도_사전규격_회차는_SUCCESS로_남는다() {
    // Given
    givenBothLastSuccess();
    when(bidClient.fetchPage(anyString(), anyString(), anyInt(), anyInt()))
        .thenThrow(
            new G2bCallException("실패1", null),
            new G2bCallException("실패2", null),
            new G2bCallException("실패3", null),
            new G2bCallException("실패4", null));

    // When
    new BidCollectScheduler(bidRound).run();
    new PreSpecCollectScheduler(round).run();

    // Then
    List<Map<String, Object>> bidFailed = rowsOf("BID", "FAILED");
    assertThat(bidFailed).hasSize(1);
    assertThat(bidFailed.get(0).get("ERROR_CODE")).isNull();
    assertThat(bidFailed.get(0).get("RETRY_COUNT")).isEqualTo(3);
    assertThat(rowsOf("BID", "SUCCESS")).isEmpty();
    List<Map<String, Object>> preSuccess = rowsOf("PRE_SPEC", "SUCCESS");
    assertThat(preSuccess).hasSize(1);
    assertThat(preSuccess.get(0).get("INSERTED_COUNT")).isEqualTo(10);
    assertThat(rowsOf("PRE_SPEC", "FAILED")).isEmpty();
  }

  // 05.7-10 ③
  @Test
  void 사전규격이_한도초과_22로_실패해도_공고_회차는_SUCCESS로_남는다() {
    // Given
    givenBothLastSuccess();
    when(client.fetchPage(anyString(), anyString(), anyInt(), anyInt()))
        .thenThrow(new G2bApiException("22", "LIMITED_NUMBER_OF_SERVICE_REQUESTS_EXCEEDS"));
    when(bidClient.fetchPage(anyString(), anyString(), anyInt(), anyInt()))
        .thenReturn(new G2bBidPage("00", 0, 1, 999, List.of()));

    // When
    new PreSpecCollectScheduler(round).run();
    new BidCollectScheduler(bidRound).run();

    // Then
    List<Map<String, Object>> preFailed = rowsOf("PRE_SPEC", "FAILED");
    assertThat(preFailed).hasSize(1);
    assertThat(preFailed.get(0).get("ERROR_CODE")).isEqualTo("22");
    assertThat(preFailed.get(0).get("RETRY_COUNT")).isEqualTo(0);
    assertThat(rowsOf("PRE_SPEC", "SUCCESS")).isEmpty();
    assertThat(rowsOf("BID", "SUCCESS")).hasSize(1);
    assertThat(rowsOf("BID", "FAILED")).isEmpty();
  }
}
