package com.ssafy.bidalarm.bid.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

import com.ssafy.bidalarm.bid.mapper.CollectLogMapper;
import com.ssafy.bidalarm.bid.service.CollectLogRecorder;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

/** FR-DATA-05.8 앱 시작 때 남은 RUNNING 정리. H2 + 고정 시계(KST). */
@SpringBootTest
@ExtendWith(OutputCaptureExtension.class)
class CollectLogCleanupRunnerTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final LocalDateTime AT_1800_20 = LocalDateTime.of(2026, 12, 2, 18, 0, 20);
  private static final LocalDateTime AT_1805 = LocalDateTime.of(2026, 12, 2, 18, 5);
  private static final String MESSAGE = "끝나지 않은 채 앱이 다시 시작됨";

  record Row(
      long id,
      String jobType,
      LocalDateTime rangeStart,
      LocalDateTime rangeEnd,
      String status,
      int insertedCount,
      int updatedCount,
      int failedCount,
      int retryCount,
      String errorCode,
      String errorMessage,
      LocalDateTime startedAt,
      LocalDateTime finishedAt) {}

  @Autowired CollectLogRecorder recorder;
  @Autowired DataSource dataSource;
  @MockitoSpyBean CollectLogMapper mapper;

  JdbcTemplate jdbc;

  @BeforeEach
  void setUp() {
    jdbc = new JdbcTemplate(dataSource);
    jdbc.update("DELETE FROM collect_log");
  }

  /** 커밋하는 테스트라 같은 H2를 쓰는 다른 테스트에 행을 남기지 않는다. */
  @AfterEach
  void tearDown() {
    jdbc.update("DELETE FROM collect_log");
  }

  private static Clock clockAt(LocalDateTime kst) {
    return Clock.fixed(kst.atZone(KST).toInstant(), KST);
  }

  private static LocalDateTime time(Timestamp t) {
    return t == null ? null : t.toLocalDateTime();
  }

  private List<Row> rows() {
    return jdbc.query(
        "SELECT * FROM collect_log ORDER BY id",
        (rs, i) ->
            new Row(
                rs.getLong("id"),
                rs.getString("job_type"),
                time(rs.getTimestamp("range_start")),
                time(rs.getTimestamp("range_end")),
                rs.getString("status"),
                rs.getInt("inserted_count"),
                rs.getInt("updated_count"),
                rs.getInt("failed_count"),
                rs.getInt("retry_count"),
                rs.getString("error_code"),
                rs.getString("error_message"),
                time(rs.getTimestamp("started_at")),
                time(rs.getTimestamp("finished_at"))));
  }

  /** 이력 네 행: BID RUNNING, PRE_SPEC RUNNING, BID SUCCESS, PRE_SPEC FAILED. */
  private void insertFourRows() {
    jdbc.update(
        "INSERT INTO collect_log (job_type, range_start, range_end, status, inserted_count,"
            + " updated_count, failed_count, retry_count, started_at)"
            + " VALUES ('BID', ?, ?, 'RUNNING', 3, 2, 1, 1, ?)",
        LocalDateTime.of(2026, 12, 2, 11, 30),
        LocalDateTime.of(2026, 12, 2, 14, 0),
        LocalDateTime.of(2026, 12, 2, 14, 0));
    jdbc.update(
        "INSERT INTO collect_log (job_type, range_start, range_end, status, inserted_count,"
            + " updated_count, failed_count, retry_count, started_at)"
            + " VALUES ('PRE_SPEC', ?, ?, 'RUNNING', 5, 4, 0, 2, ?)",
        LocalDateTime.of(2026, 11, 25, 14, 0),
        LocalDateTime.of(2026, 12, 2, 14, 0),
        LocalDateTime.of(2026, 12, 2, 14, 0, 5));
    jdbc.update(
        "INSERT INTO collect_log (job_type, range_start, range_end, status, inserted_count,"
            + " updated_count, failed_count, retry_count, started_at, finished_at)"
            + " VALUES ('BID', ?, ?, 'SUCCESS', 7, 6, 5, 4, ?, ?)",
        LocalDateTime.of(2026, 12, 2, 9, 30),
        LocalDateTime.of(2026, 12, 2, 12, 0),
        LocalDateTime.of(2026, 12, 2, 12, 0),
        LocalDateTime.of(2026, 12, 2, 12, 0, 40));
    jdbc.update(
        "INSERT INTO collect_log (job_type, range_start, range_end, status, inserted_count,"
            + " updated_count, failed_count, retry_count, error_code, error_message,"
            + " started_at, finished_at)"
            + " VALUES ('PRE_SPEC', ?, ?, 'FAILED', 1, 2, 3, 3, '22', '한도 초과', ?, ?)",
        LocalDateTime.of(2026, 11, 25, 12, 0),
        LocalDateTime.of(2026, 12, 2, 12, 0),
        LocalDateTime.of(2026, 12, 2, 12, 0),
        LocalDateTime.of(2026, 12, 2, 12, 0, 30));
  }

  private static Row failedOf(Row r) {
    return new Row(
        r.id(),
        r.jobType(),
        r.rangeStart(),
        r.rangeEnd(),
        "FAILED",
        r.insertedCount(),
        r.updatedCount(),
        r.failedCount(),
        r.retryCount(),
        null,
        MESSAGE,
        r.startedAt(),
        AT_1800_20);
  }

  private static long warnLinesWithTwo(CapturedOutput output) {
    return Arrays.stream(output.getAll().split("\\R"))
        .filter(line -> line.contains("WARN") && line.contains("2건"))
        .count();
  }

  private static long warnLinesWithCount(CapturedOutput output) {
    return Arrays.stream(output.getAll().split("\\R"))
        .filter(line -> line.contains("WARN") && line.matches(".*\\d+건.*"))
        .count();
  }

  private static long errorLinesWith(CapturedOutput output, String message) {
    return Arrays.stream(output.getAll().split("\\R"))
        .filter(line -> line.contains("ERROR") && line.contains(message))
        .count();
  }

  // 05.8-1
  @Test
  void RUNNING_두_행만_FAILED로_바꾸고_나머지는_그대로_두며_WARN_한_줄에_2건을_남긴다(CapturedOutput output) {
    // Given
    insertFourRows();
    List<Row> before = rows();
    long warnBefore = warnLinesWithTwo(output);
    long countWarnBefore = warnLinesWithCount(output);

    // When
    new CollectLogCleanupRunner(recorder, clockAt(AT_1800_20)).run(null);

    // Then
    assertThat(rows())
        .containsExactly(
            failedOf(before.get(0)), failedOf(before.get(1)), before.get(2), before.get(3));
    assertThat(warnLinesWithTwo(output) - warnBefore).isEqualTo(1);
    assertThat(warnLinesWithCount(output) - countWarnBefore).isEqualTo(1);
  }

  // 05.8-2
  @Test
  void 남은_RUNNING이_없으면_행을_바꾸지_않고_WARN도_늘지_않는다(CapturedOutput output) {
    // Given: 1번 상황을 먼저 정리한 상태
    insertFourRows();
    List<Row> before = rows();
    long warnStart = warnLinesWithTwo(output);
    new CollectLogCleanupRunner(recorder, clockAt(AT_1800_20)).run(null);
    List<Row> cleaned = rows();
    assertThat(cleaned.get(0)).isEqualTo(failedOf(before.get(0)));
    assertThat(cleaned.get(1)).isEqualTo(failedOf(before.get(1)));
    long warnAfterFirst = warnLinesWithTwo(output);
    assertThat(warnAfterFirst - warnStart).isEqualTo(1);
    long countWarnAfterFirst = warnLinesWithCount(output);

    // When: 18:05에 한 번 더
    new CollectLogCleanupRunner(recorder, clockAt(AT_1805)).run(null);

    // Then
    assertThat(rows()).isEqualTo(cleaned);
    assertThat(warnLinesWithTwo(output)).isEqualTo(warnAfterFirst);
    assertThat(warnLinesWithCount(output)).isEqualTo(countWarnAfterFirst);
  }

  // 05.8-3
  @Test
  void 정리_UPDATE가_DB_예외여도_밖으로_나오지_않고_ERROR_한_줄에_예외_메시지를_남긴다(CapturedOutput output) {
    // Given
    insertFourRows();
    doThrow(new DataIntegrityViolationException("정리 DB 오류"))
        .when(mapper)
        .failAllRunning(any(), any());

    // When / Then
    assertThatCode(() -> new CollectLogCleanupRunner(recorder, clockAt(AT_1800_20)).run(null))
        .doesNotThrowAnyException();
    assertThat(errorLinesWith(output, "정리 DB 오류")).isEqualTo(1);
  }
}
