package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import com.ssafy.bidalarm.bid.mapper.CollectLogMapper;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-DATA-05.1 이력 기록기 (공고·사전규격 공통). H2 + JdbcTemplate 로 행을 읽는다. */
@SpringBootTest
@ExtendWith(OutputCaptureExtension.class)
class CollectLogRecorderTest {

  private static final LocalDateTime R_START = LocalDateTime.of(2026, 12, 2, 11, 30);
  private static final LocalDateTime R_END = LocalDateTime.of(2026, 12, 2, 14, 0);
  private static final LocalDateTime STARTED = LocalDateTime.of(2026, 12, 2, 14, 0, 30);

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
  @Autowired CollectLogMapper mapper;
  @Autowired DataSource dataSource;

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

  private Row row(long id) {
    return rows().stream().filter(r -> r.id() == id).findFirst().orElseThrow();
  }

  private long insertRaw(String jobType, String status, LocalDateTime rangeEnd) {
    jdbc.update(
        "INSERT INTO collect_log (job_type, range_start, range_end, status, inserted_count,"
            + " updated_count, failed_count, retry_count, error_code, error_message, started_at,"
            + " finished_at) VALUES (?, ?, ?, ?, 7, 8, 9, 2, NULL, NULL, ?, NULL)",
        jobType,
        rangeEnd.minusHours(2),
        rangeEnd,
        status,
        rangeEnd);
    return jdbc.queryForObject("SELECT MAX(id) FROM collect_log", Long.class);
  }

  private long startRunning() {
    return recorder.start(CollectJobType.BID, R_START, R_END, STARTED);
  }

  @Test
  @DisplayName("[1] start는 id를 돌려주고 RUNNING 행을 인자 그대로 한 줄 만든다")
  void start는_RUNNING_행을_인자_그대로_만든다() {
    long id = startRunning();

    List<Row> rows = rows();
    assertThat(rows).hasSize(1);
    assertThat(rows.get(0))
        .isEqualTo(
            new Row(id, "BID", R_START, R_END, "RUNNING", 0, 0, 0, 0, null, null, STARTED, null));
  }

  @Test
  @DisplayName("[2] succeed는 RUNNING 행을 SUCCESS로 바꾸고 건수·종료 시각을 쓴다")
  void succeed는_행을_SUCCESS로_바꾼다() {
    long id = startRunning();

    recorder.succeed(id, 3, 2, 1, 1, LocalDateTime.of(2026, 12, 2, 14, 0, 45));

    assertThat(rows()).hasSize(1);
    assertThat(row(id))
        .isEqualTo(
            new Row(
                id,
                "BID",
                R_START,
                R_END,
                "SUCCESS",
                3,
                2,
                1,
                1,
                null,
                null,
                STARTED,
                LocalDateTime.of(2026, 12, 2, 14, 0, 45)));
  }

  @Test
  @DisplayName("[3] fail은 RUNNING 행을 FAILED로 바꾸고 오류 코드·메시지·재시도 횟수를 쓴다")
  void fail은_행을_FAILED로_바꾼다() {
    long id = startRunning();

    recorder.fail(id, "22", "한도 초과", 0, 0, 0, 3, LocalDateTime.of(2026, 12, 2, 14, 1, 10));

    assertThat(row(id))
        .isEqualTo(
            new Row(
                id,
                "BID",
                R_START,
                R_END,
                "FAILED",
                0,
                0,
                0,
                3,
                "22",
                "한도 초과",
                STARTED,
                LocalDateTime.of(2026, 12, 2, 14, 1, 10)));
  }

  @Test
  @DisplayName("[4] 오류 코드가 null이어도 FAILED로 쓰고 코드는 NULL, 건수는 그대로 남는다")
  void 오류_코드가_null이면_NULL로_쓴다() {
    long id = startRunning();

    recorder.fail(id, null, "조달청 응답이 JSON이 아닙니다.", 5, 1, 0, 0, R_END);

    Row r = row(id);
    assertThat(r.status()).isEqualTo("FAILED");
    assertThat(r.errorCode()).isNull();
    assertThat(r.errorMessage()).isEqualTo("조달청 응답이 JSON이 아닙니다.");
    assertThat(r.insertedCount()).isEqualTo(5);
    assertThat(r.updatedCount()).isEqualTo(1);
    assertThat(r.failedCount()).isZero();
  }

  @Test
  @DisplayName("[4] 오류 메시지가 null이어도 FAILED로 쓰고 메시지는 NULL")
  void 오류_메시지가_null이면_NULL로_쓴다() {
    long id = startRunning();

    recorder.fail(id, "22", null, 5, 1, 0, 0, R_END);

    Row r = row(id);
    assertThat(r.status()).isEqualTo("FAILED");
    assertThat(r.errorCode()).isEqualTo("22");
    assertThat(r.errorMessage()).isNull();
  }

  @Test
  @DisplayName("[5] 메시지가 정확히 1,000자면 그대로 저장한다")
  void 메시지_1000자는_그대로_저장한다() {
    long id = startRunning();

    recorder.fail(id, "22", "가".repeat(1000), 0, 0, 0, 0, R_END);

    assertThat(row(id).errorMessage()).hasSize(1000);
  }

  @Test
  @DisplayName("[5] 메시지가 1,001자면 1,000자로 자르고 예외 없이 저장한다")
  void 메시지_1001자는_1000자로_자른다() {
    long id = startRunning();

    assertThatCode(() -> recorder.fail(id, "22", "가".repeat(1001), 0, 0, 0, 0, R_END))
        .doesNotThrowAnyException();

    assertThat(row(id).errorMessage()).hasSize(1000);
  }

  @Test
  @DisplayName("[5] 1,000자 경계에 이모지가 걸리면 이모지를 쪼개지 않고 빼서 999자로 저장한다")
  void 경계의_이모지는_쪼개지_않고_뺀다() {
    long id = startRunning();

    assertThatCode(() -> recorder.fail(id, "22", "가".repeat(999) + "😀", 0, 0, 0, 0, R_END))
        .doesNotThrowAnyException();

    assertThat(row(id).errorMessage()).isEqualTo("가".repeat(999));
  }

  @Test
  @DisplayName("[6] SUCCESS 행에 fail을 불러도 행은 그대로이고 예외 없이 WARN 로그에 id를 남긴다")
  void SUCCESS_행에_fail은_무시하고_WARN을_남긴다(CapturedOutput output) {
    long id = insertRaw("BID", "SUCCESS", R_END);
    Row before = row(id);

    assertThatCode(() -> recorder.fail(id, "22", "한도 초과", 0, 0, 0, 3, R_END))
        .doesNotThrowAnyException();

    assertThat(row(id)).isEqualTo(before);
    assertThat(rows()).hasSize(1);
    assertThat(output.getAll()).contains("WARN").contains(String.valueOf(id));
  }

  @Test
  @DisplayName("[6] FAILED 행에 succeed를 불러도 행은 그대로이고 예외 없이 WARN 로그에 id를 남긴다")
  void FAILED_행에_succeed는_무시하고_WARN을_남긴다(CapturedOutput output) {
    long id = insertRaw("BID", "FAILED", R_END);
    Row before = row(id);

    assertThatCode(() -> recorder.succeed(id, 3, 2, 1, 1, R_END)).doesNotThrowAnyException();

    assertThat(row(id)).isEqualTo(before);
    assertThat(rows()).hasSize(1);
    assertThat(output.getAll()).contains("WARN").contains(String.valueOf(id));
  }

  @Test
  @DisplayName("[6] 없는 id 9999에 succeed를 불러도 행이 늘지 않고 예외 없이 WARN 로그에 id를 남긴다")
  void 없는_id에_succeed는_무시하고_WARN을_남긴다(CapturedOutput output) {
    assertThatCode(() -> recorder.succeed(9999L, 3, 2, 1, 1, R_END)).doesNotThrowAnyException();

    assertThat(rows()).isEmpty();
    assertThat(output.getAll()).contains("WARN").contains("9999");
  }

  @Test
  @DisplayName("[7] BID 진행 중에 PRE_SPEC을 시작하고 끝내도 PRE_SPEC 행만 SUCCESS가 된다")
  void 작업_종류가_서로_섞이지_않는다() {
    long bidId = startRunning();

    long preSpecId = recorder.start(CollectJobType.PRE_SPEC, R_START, R_END, STARTED);
    recorder.succeed(preSpecId, 1, 0, 0, 0, R_END);

    assertThat(row(preSpecId).jobType()).isEqualTo("PRE_SPEC");
    assertThat(row(preSpecId).status()).isEqualTo("SUCCESS");
    assertThat(row(bidId).status()).isEqualTo("RUNNING");
  }

  @Test
  @DisplayName("[8] 회귀 보호 BID·PRE_SPEC 각각 SUCCESS 끝 시각 12시만 마지막 성공으로 본다")
  void 마지막_성공_조회는_SUCCESS만_본다() {
    LocalDateTime t12 = LocalDateTime.of(2026, 12, 2, 12, 0);
    LocalDateTime t14 = LocalDateTime.of(2026, 12, 2, 14, 0);
    LocalDateTime t16 = LocalDateTime.of(2026, 12, 2, 16, 0);
    for (String type : List.of("BID", "PRE_SPEC")) {
      insertRaw(type, "SUCCESS", t12);
      insertRaw(type, "FAILED", t14);
      insertRaw(type, "RUNNING", t16);
    }

    assertThat(mapper.findLastBidSuccessEnd()).contains(t12);
    assertThat(mapper.findLastPreSpecSuccessEnd()).contains(t12);
  }

  @Test
  @DisplayName("[9] 초 미만 시각은 잘라서 저장한다")
  void 초_미만은_자른다() {
    long id =
        recorder.start(
            CollectJobType.BID,
            R_START,
            R_END,
            LocalDateTime.of(2026, 12, 2, 14, 0, 59, 700_000_000));

    recorder.succeed(id, 0, 0, 0, 0, LocalDateTime.of(2026, 12, 2, 14, 1, 0, 999_000_000));

    Row r = row(id);
    assertThat(r.startedAt()).isEqualTo(LocalDateTime.of(2026, 12, 2, 14, 0, 59));
    assertThat(r.finishedAt()).isEqualTo(LocalDateTime.of(2026, 12, 2, 14, 1, 0));
  }
}
