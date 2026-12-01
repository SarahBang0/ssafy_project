package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.bidalarm.bid.mapper.BidNoticeMapper;
import com.ssafy.bidalarm.global.client.G2bApiException;
import com.ssafy.bidalarm.global.client.G2bBidClient;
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
    assertThat(row.get("FINISHED_AT")).isNull();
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
    assertThat(count("collect_log")).isEqualTo(1);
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
    assertThat(count("collect_log")).isEqualTo(1);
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
    assertThat(count("collect_log")).isEqualTo(1);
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
}
