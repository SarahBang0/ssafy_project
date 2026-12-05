package com.ssafy.bidalarm.prespec.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ssafy.bidalarm.prespec.domain.CleanedPreSpec;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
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
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-DATA-09.4 사전규격번호로 중복 없이 저장 (upsert). H2(MySQL 모드) 통합 테스트. */
@SpringBootTest
@ExtendWith(OutputCaptureExtension.class)
class PreSpecSaverTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final LocalDateTime T0900 = LocalDateTime.of(2026, 12, 2, 9, 0, 0);
  private static final LocalDateTime T1000 = LocalDateTime.of(2026, 12, 2, 10, 0, 0);
  private static final LocalDateTime T1100 = LocalDateTime.of(2026, 12, 2, 11, 0, 0);
  // 다른 테스트 데이터와 겹치지 않도록 T094로 시작하는 번호와 9401 id만 쓴다.
  private static final String A = "T0940000001";
  private static final String B = "T0940000002";
  private static final String C = "T0940000003";
  private static final long COMPANY_ID = 9401L;
  private static final long MEMBER_ID = 9401L;

  /** 시각을 테스트에서 바꿀 수 있는 시계. */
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
  static class ClockConfig {
    @Bean
    @Primary
    MutableClock testClock() {
      return new MutableClock();
    }
  }

  @Autowired PreSpecSaver saver;
  @Autowired MutableClock clock;
  @Autowired DataSource dataSource;

  JdbcTemplate jdbc;

  @BeforeEach
  void setUp() {
    jdbc = new JdbcTemplate(dataSource);
    cleanUp();
    clock.setKst(T1000);
  }

  /** 이 테스트는 커밋하므로, 같은 H2를 쓰는 다른 테스트 클래스에 행을 남기지 않는다. */
  @AfterEach
  void tearDown() {
    cleanUp();
  }

  private void cleanUp() {
    jdbc.update("DELETE FROM watch WHERE company_id = ?", COMPANY_ID);
    jdbc.update("DELETE FROM member WHERE id = ?", MEMBER_ID);
    jdbc.update("DELETE FROM company WHERE id = ?", COMPANY_ID);
    jdbc.update("DELETE FROM pre_spec WHERE pre_spec_no LIKE 'T094%'");
  }

  // ---- 도우미 ----

  private static CleanedPreSpec spec(String no, String title, String bidNoticeNos, String rawJson) {
    return new CleanedPreSpec(
        no,
        title,
        "발주기관",
        "수요기관",
        1_000_000L,
        LocalDateTime.of(2026, 12, 10, 18, 0, 0),
        LocalDateTime.of(2026, 12, 1, 9, 0, 0),
        LocalDateTime.of(2026, 12, 1, 10, 0, 0),
        bidNoticeNos,
        "https://www.g2b.go.kr/spec",
        rawJson);
  }

  private static CleanedPreSpec spec(String no, String title) {
    return spec(no, title, null, "{\"a\":1}");
  }

  private int count() {
    return jdbc.queryForObject(
        "SELECT COUNT(*) FROM pre_spec WHERE pre_spec_no LIKE 'T094%'", Integer.class);
  }

  private String titleOf(String no) {
    return jdbc.queryForObject(
        "SELECT title FROM pre_spec WHERE pre_spec_no = ?", String.class, no);
  }

  private String bidNoticeNosOf(String no) {
    return jdbc.queryForObject(
        "SELECT bid_notice_nos FROM pre_spec WHERE pre_spec_no = ?", String.class, no);
  }

  private LocalDateTime collectedAtOf(String no) {
    return jdbc.queryForObject(
        "SELECT collected_at FROM pre_spec WHERE pre_spec_no = ?", LocalDateTime.class, no);
  }

  private void insertExisting(String no, String title, String bidNoticeNos, LocalDateTime at) {
    jdbc.update(
        "INSERT INTO pre_spec (pre_spec_no, title, bid_notice_nos, raw_json, collected_at)"
            + " VALUES (?, ?, ?, '{}', ?)",
        no,
        title,
        bidNoticeNos,
        at);
  }

  // 케이스 1
  @Test
  void 빈_DB에_사전규격_1건을_저장하면_행이_생기고_칸_값과_수집시각이_넣은_대로이며_저장건수가_1이다() {
    clock.setKst(T1000);

    PreSpecSaveResult result = saver.save(List.of(spec(A, "새 사전규격")));

    assertThat(result).isEqualTo(new PreSpecSaveResult(1, 0, 1, 0));
    assertThat(count()).isEqualTo(1);
    assertThat(titleOf(A)).isEqualTo("새 사전규격");
    assertThat(
            jdbc.queryForObject(
                "SELECT order_agency_name FROM pre_spec WHERE pre_spec_no = ?", String.class, A))
        .isEqualTo("발주기관");
    assertThat(
            jdbc.queryForObject(
                "SELECT budget_amount FROM pre_spec WHERE pre_spec_no = ?", Long.class, A))
        .isEqualTo(1_000_000L);
    assertThat(
            jdbc.queryForObject(
                "SELECT opinion_close_at FROM pre_spec WHERE pre_spec_no = ?",
                LocalDateTime.class,
                A))
        .isEqualTo(LocalDateTime.of(2026, 12, 10, 18, 0, 0));
    assertThat(
            jdbc.queryForObject(
                "SELECT raw_json FROM pre_spec WHERE pre_spec_no = ?", String.class, A))
        .isEqualTo("{\"a\":1}");
    assertThat(bidNoticeNosOf(A)).isNull();
    assertThat(collectedAtOf(A)).isEqualTo(T1000);
  }

  // 케이스 2
  @Test
  void 같은_사전규격번호를_다시_저장하면_행은_그대로고_사업명_원문_본공고번호_수집시각이_갱신된다() {
    insertExisting(A, "원래", null, T0900);
    clock.setKst(T1100);

    saver.save(List.of(spec(A, "바뀜", "R26BK01", "{\"v\":2}")));

    assertThat(count()).isEqualTo(1);
    assertThat(titleOf(A)).isEqualTo("바뀜");
    assertThat(
            jdbc.queryForObject(
                "SELECT raw_json FROM pre_spec WHERE pre_spec_no = ?", String.class, A))
        .isEqualTo("{\"v\":2}");
    assertThat(bidNoticeNosOf(A)).isEqualTo("R26BK01");
    assertThat(collectedAtOf(A)).isEqualTo(T1100);
  }

  // 케이스 3
  @Test
  void 이번_본공고번호가_NULL이면_있던_값을_유지하고_다른_칸은_갱신한다() {
    insertExisting(A, "원래", "R26BK01", T0900);

    saver.save(List.of(spec(A, "바뀜", null, "{\"a\":1}")));

    assertThat(bidNoticeNosOf(A)).isEqualTo("R26BK01");
    assertThat(titleOf(A)).isEqualTo("바뀜");
  }

  // 케이스 4
  @Test
  void 같은_목록을_두_번_저장해도_행_수가_같다() {
    List<CleanedPreSpec> list = List.of(spec(A, "가"), spec(B, "나"));

    saver.save(list);
    saver.save(list);

    assertThat(count()).isEqualTo(2);
  }

  // 케이스 5
  @Test
  void 한_목록_안에_같은_번호가_두_번이면_한_행이고_나중_항목의_사업명이_남는다() {
    saver.save(List.of(spec(A, "앞"), spec(A, "뒤")));

    assertThat(count()).isEqualTo(1);
    assertThat(titleOf(A)).isEqualTo("뒤");
  }

  // 케이스 6
  @Test
  void 사업명이_NULL인_사전규격은_건너뛰고_나머지만_저장하며_예외_없이_WARN에_번호를_남긴다(CapturedOutput output) {
    List<CleanedPreSpec> list = List.of(spec(A, "정상1"), spec(B, null), spec(C, "정상2"));

    PreSpecSaveResult[] holder = new PreSpecSaveResult[1];
    assertThatCode(() -> holder[0] = saver.save(list)).doesNotThrowAnyException();

    assertThat(holder[0]).isEqualTo(new PreSpecSaveResult(2, 1, 2, 0));
    assertThat(count()).isEqualTo(2);
    assertThat(output.getAll()).contains("WARN").contains(B);
  }

  // 케이스 7
  @Test
  void 사전규격번호가_NULL인_항목은_건너뛰고_WARN에_목록_순번을_남긴다(CapturedOutput output) {
    List<CleanedPreSpec> list = List.of(spec(A, "정상1"), spec(null, "번호없음"), spec(C, "정상2"));

    PreSpecSaveResult result = saver.save(list);

    assertThat(result).isEqualTo(new PreSpecSaveResult(2, 1, 2, 0));
    assertThat(output.getAll()).contains("WARN").contains("목록 순번 2");
  }

  // 케이스 8
  @Test
  void 목록_중_DB_오류가_나면_예외를_던지고_이번_저장으로_바뀐_행이_없다() {
    insertExisting(B, "원래", null, T0900);
    List<CleanedPreSpec> list = List.of(spec(A, "새 사전규격"), spec(B, "바뀜", null, null));

    assertThatThrownBy(() -> saver.save(list)).isInstanceOf(DataAccessException.class);

    assertThat(
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM pre_spec WHERE pre_spec_no = ?", Integer.class, A))
        .isZero();
    assertThat(titleOf(B)).isEqualTo("원래");
  }

  // 케이스 9
  @Test
  void 찜이_걸린_사전규격을_다시_저장해도_예외_없이_찜_행은_그대로고_사전규격만_갱신된다() {
    insertExisting(A, "원래", null, T0900);
    jdbc.update("INSERT INTO company (id, name) VALUES (?, '테스트건설')", COMPANY_ID);
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (?, ?, 'prespec-saver@test.com', 'unused-hash', '홍길동', 'OWNER', 'ACTIVE')",
        MEMBER_ID,
        COMPANY_ID);
    jdbc.update(
        "INSERT INTO watch (company_id, pre_spec_no, status, memo, created_by, updated_by)"
            + " VALUES (?, ?, 'PRE_SPEC', '메모', ?, ?)",
        COMPANY_ID,
        A,
        MEMBER_ID,
        MEMBER_ID);
    Long watchId = jdbc.queryForObject("SELECT id FROM watch WHERE pre_spec_no = ?", Long.class, A);

    assertThatCode(() -> saver.save(List.of(spec(A, "바뀜")))).doesNotThrowAnyException();

    assertThat(
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM watch WHERE pre_spec_no = ?", Integer.class, A))
        .isEqualTo(1);
    assertThat(jdbc.queryForObject("SELECT id FROM watch WHERE pre_spec_no = ?", Long.class, A))
        .isEqualTo(watchId);
    assertThat(jdbc.queryForObject("SELECT status FROM watch WHERE id = ?", String.class, watchId))
        .isEqualTo("PRE_SPEC");
    assertThat(jdbc.queryForObject("SELECT memo FROM watch WHERE id = ?", String.class, watchId))
        .isEqualTo("메모");
    assertThat(titleOf(A)).isEqualTo("바뀜");
  }

  // 케이스 10
  @Test
  void 빈_목록이면_저장건수_0_건너뜀_0이고_행이_없다() {
    PreSpecSaveResult result = saver.save(List.of());

    assertThat(result).isEqualTo(new PreSpecSaveResult(0, 0));
    assertThat(count()).isZero();
  }

  // ---- FR-DATA-05.6 신규·변경 건수 ----

  private static CleanedPreSpec specWithoutBudget(String no, String title) {
    return new CleanedPreSpec(
        no,
        title,
        "발주기관",
        "수요기관",
        null,
        null,
        LocalDateTime.of(2026, 12, 1, 9, 0, 0),
        LocalDateTime.of(2026, 12, 1, 10, 0, 0),
        null,
        "https://www.g2b.go.kr/spec",
        "{\"a\":1}");
  }

  // 05.6-1
  @Test
  void 빈_DB에_새_2건을_저장하면_신규_2다() {
    clock.setKst(T1000);

    PreSpecSaveResult result = saver.save(List.of(spec(A, "가"), specWithoutBudget(B, "나")));

    assertThat(result).isEqualTo(new PreSpecSaveResult(2, 0, 2, 0));
  }

  // 05.6-1
  @Test
  void 같은_목록을_다시_저장하면_변경_0이고_수집시각만_새_시각이다_NULL_대_NULL은_같다() {
    List<CleanedPreSpec> list = List.of(spec(A, "가"), specWithoutBudget(B, "나"));
    clock.setKst(T1000);
    PreSpecSaveResult first = saver.save(list);
    clock.setKst(T1000.plusMinutes(1));

    PreSpecSaveResult second = saver.save(list);

    assertThat(first).isEqualTo(new PreSpecSaveResult(2, 0, 2, 0));
    assertThat(second).isEqualTo(new PreSpecSaveResult(2, 0, 0, 0));
    assertThat(collectedAtOf(A)).isEqualTo(T1000.plusMinutes(1));
    assertThat(collectedAtOf(B)).isEqualTo(T1000.plusMinutes(1));
  }

  // 05.6-2
  @Test
  void 사업명만_바꿔_저장하면_변경_1이다() {
    PreSpecSaveResult first = saver.save(List.of(spec(A, "원래")));

    PreSpecSaveResult second = saver.save(List.of(spec(A, "바뀜")));

    assertThat(first).isEqualTo(new PreSpecSaveResult(1, 0, 1, 0));
    assertThat(second).isEqualTo(new PreSpecSaveResult(1, 0, 0, 1));
  }

  // 05.6-2
  @Test
  void raw_json만_바꿔_저장하면_변경이_아니다() {
    PreSpecSaveResult first = saver.save(List.of(spec(A, "원래", null, "{\"a\":1}")));

    PreSpecSaveResult second = saver.save(List.of(spec(A, "원래", null, "{\"a\":2}")));

    assertThat(first).isEqualTo(new PreSpecSaveResult(1, 0, 1, 0));
    assertThat(second).isEqualTo(new PreSpecSaveResult(1, 0, 0, 0));
  }

  // 05.6-3
  @Test
  void 본공고번호가_NULL_값_NULL_다른_값으로_바뀌는_단계마다_변경을_바르게_센다() {
    PreSpecSaveResult first = saver.save(List.of(spec(A, "같음", null, "{\"a\":1}")));

    PreSpecSaveResult toValueA = saver.save(List.of(spec(A, "같음", "R26BK01", "{\"a\":1}")));
    String afterA = bidNoticeNosOf(A);
    PreSpecSaveResult backToNull = saver.save(List.of(spec(A, "같음", null, "{\"a\":1}")));
    String afterNull = bidNoticeNosOf(A);
    PreSpecSaveResult toValueB = saver.save(List.of(spec(A, "같음", "R26BK02", "{\"a\":1}")));
    String afterB = bidNoticeNosOf(A);

    assertThat(first).isEqualTo(new PreSpecSaveResult(1, 0, 1, 0));
    assertThat(toValueA).isEqualTo(new PreSpecSaveResult(1, 0, 0, 1));
    assertThat(afterA).isEqualTo("R26BK01");
    assertThat(backToNull).isEqualTo(new PreSpecSaveResult(1, 0, 0, 0));
    assertThat(afterNull).isEqualTo("R26BK01");
    assertThat(toValueB).isEqualTo(new PreSpecSaveResult(1, 0, 0, 1));
    assertThat(afterB).isEqualTo("R26BK02");
  }

  // 05.6-4
  @Test
  void 한_목록에_같은_번호가_사업명이_달라_두_번이면_신규_1_변경_1이다() {
    PreSpecSaveResult result = saver.save(List.of(spec(A, "앞"), spec(A, "뒤")));

    assertThat(result).isEqualTo(new PreSpecSaveResult(2, 0, 1, 1));
  }

  // 05.6-4
  @Test
  void 한_목록에_완전히_같은_항목이_두_번이면_신규_1_변경_0이다() {
    PreSpecSaveResult result = saver.save(List.of(spec(A, "같음"), spec(A, "같음")));

    assertThat(result).isEqualTo(new PreSpecSaveResult(2, 0, 1, 0));
  }
}
