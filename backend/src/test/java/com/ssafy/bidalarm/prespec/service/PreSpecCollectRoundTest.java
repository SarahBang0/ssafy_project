package com.ssafy.bidalarm.prespec.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.bidalarm.global.client.G2bCallException;
import com.ssafy.bidalarm.global.client.G2bPreSpecClient;
import com.ssafy.bidalarm.global.client.G2bRetrySleeper;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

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
    assertThat(row.get("FINISHED_AT")).isNull();
    assertThat(row.get("ERROR_CODE")).isNull();
    assertThat(row.get("ERROR_MESSAGE")).isNull();
    assertThat(((Number) row.get("INSERTED_COUNT")).intValue()).isZero();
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
    assertThat(logCount()).isEqualTo(1);
    assertThat(output.getAll()).contains("ERROR").contains("202611251400");
    assertThatThrownBy(() -> round.runOnce()).isSameAs(failure);
    verify(client, times(8)).fetchPage("202611251400", "202612021400", 1, 999);
  }
}
