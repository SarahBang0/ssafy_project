package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.bid.mapper.BidNoticeMapper;
import com.ssafy.bidalarm.global.client.G2bBidClient;
import com.ssafy.bidalarm.global.client.G2bBidNotice;
import com.ssafy.bidalarm.global.client.G2bBidPage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.LinkedHashMap;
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
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

/** FR-DATA-06.4 받은 뒤 자동 계산: 언제·무엇을 부르는가. 가짜 Client + 가짜 Updater + H2 + 고정 시계(KST). */
@SpringBootTest
@ExtendWith(OutputCaptureExtension.class)
class BidChangeIngestCallTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 30, 14, 0);
  private static final LocalDateTime RANGE_START = LocalDateTime.of(2026, 11, 30, 11, 30);
  private static final CollectRange RANGE = CollectRange.of(RANGE_START, NOW);

  private static final Path SAMPLE_DIR = Path.of("..", "docs", "samples", "bid");
  private static final Path ONE_BID =
      SAMPLE_DIR.resolve("getBidPblancListInfoServc__R26BK01736987.json");
  private static final Path DAY =
      SAMPLE_DIR.resolve("getBidPblancListInfoServc__20261016-day.json");
  private static final ObjectMapper MAPPER = new ObjectMapper();

  static final String NTS = "R26BK01736987";
  static final String OTHER = "R26BK01773383";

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

  @Autowired BidRangeIngestor ingestor;
  @Autowired BidCollectRound round;
  @Autowired MutableClock clock;
  @Autowired DataSource dataSource;
  @MockitoBean G2bBidClient client;
  @MockitoBean BidChangeUpdater updater;
  @MockitoSpyBean BidNoticeSaver saver;
  @MockitoSpyBean BidNoticeMapper noticeMapper;

  JdbcTemplate jdbc;

  @BeforeEach
  void setUp() {
    jdbc = new JdbcTemplate(dataSource);
    clean();
    clock.setKst(NOW);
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

  // ---- 도우미 (BidChangeAfterIngestTest도 쓴다) ----

  static G2bBidNotice notice(Path file, String bidNo, String ord) {
    try {
      JsonNode items =
          MAPPER
              .readTree(Files.readString(file, StandardCharsets.UTF_8))
              .at("/response/body/items");
      for (JsonNode item : items) {
        if (bidNo.equals(item.path("bidNtceNo").asText())
            && ord.equals(item.path("bidNtceOrd").asText())) {
          Map<String, String> fields = new LinkedHashMap<>();
          item.fields()
              .forEachRemaining(
                  e ->
                      fields.put(e.getKey(), e.getValue().isNull() ? null : e.getValue().asText()));
          return new G2bBidNotice(fields, item.toString());
        }
      }
    } catch (IOException e) {
      throw new IllegalStateException(e);
    }
    throw new IllegalStateException(bidNo + " " + ord + " 샘플 없음");
  }

  static G2bBidNotice oneBid(String ord) {
    return notice(ONE_BID, NTS, ord);
  }

  /** 필드 하나를 바꾼 사본 (원문 raw_json은 그대로). */
  static G2bBidNotice with(G2bBidNotice base, String field, String value) {
    Map<String, String> fields = new LinkedHashMap<>(base.fields());
    fields.put(field, value);
    return new G2bBidNotice(fields, base.rawJson());
  }

  static G2bBidPage page(G2bBidNotice... items) {
    return new G2bBidPage("00", items.length, 1, 999, Arrays.asList(items));
  }

  private void stubPage(G2bBidNotice... items) {
    when(client.fetchPage(anyString(), anyString(), anyInt(), anyInt())).thenReturn(page(items));
  }

  private int count(String table) {
    return jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
  }

  private void insertSuccessLog() {
    jdbc.update(
        "INSERT INTO collect_log (job_type, range_start, range_end, status, started_at)"
            + " VALUES ('BID', ?, ?, 'SUCCESS', ?)",
        LocalDateTime.of(2026, 11, 30, 10, 0),
        LocalDateTime.of(2026, 11, 30, 12, 0),
        LocalDateTime.of(2026, 11, 30, 12, 0));
  }

  // 1
  @Test
  void 한_공고가_여러_차수로_와도_한_번만_계산한다() {
    // Given: 같은 공고번호의 000·001
    stubPage(oneBid("000"), oneBid("001"));

    // When
    ingestor.ingest(RANGE);

    // Then
    verify(updater, times(1)).update(NTS);
    verifyNoMoreInteractions(updater);
  }

  // 1
  @Test
  void 일부_차수만_필수값이_없어도_저장한_차수가_있으면_계산한다() {
    // Given: 001은 공고명이 없어 건너뜀, 000은 저장됨
    stubPage(oneBid("000"), with(oneBid("001"), "bidNtceNm", null));

    // When
    ingestor.ingest(RANGE);

    // Then
    verify(updater, times(1)).update(NTS);
  }

  // 1 (회귀 보호: 지금도 계산을 안 하므로 처음부터 통과)
  @Test
  void 모든_차수가_필수값이_없으면_계산하지_않는다() {
    // Given
    stubPage(with(oneBid("000"), "bidNtceNm", null), with(oneBid("001"), "bidNtceNm", null));

    // When
    ingestor.ingest(RANGE);

    // Then
    verifyNoInteractions(updater);
  }

  // 3
  @Test
  void 계산은_취소_반영_뒤에_부른다() {
    // Given
    stubPage(oneBid("000"), oneBid("001"));

    // When
    ingestor.ingest(RANGE);

    // Then
    InOrder order = inOrder(noticeMapper, updater);
    order.verify(noticeMapper).markCanceledNotices();
    order.verify(updater).update(NTS);
  }

  // 4
  @Test
  void 공고_하나의_계산이_예외면_그_공고번호가_든_ERROR_한_줄이_남고_나머지_공고는_계산된다(CapturedOutput output) {
    // Given
    stubPage(oneBid("000"), oneBid("001"), notice(DAY, OTHER, "000"));
    doThrow(new IllegalStateException("계산 실패")).when(updater).update(NTS);

    // When
    ingestor.ingest(RANGE);

    // Then
    List<String> errorLines =
        output.getAll().lines().filter(line -> line.contains(" ERROR ")).toList();
    assertThat(errorLines).hasSize(1);
    assertThat(errorLines.get(0)).contains(NTS);
    verify(updater).update(OTHER);
  }

  // 4
  @Test
  void 계산이_예외여도_회차의_수집_이력은_SUCCESS이고_건수는_계산이_없을_때와_같다() {
    // Given: 저장 3건(신규 3, 변경 0, 건너뜀 0)
    insertSuccessLog();
    stubPage(oneBid("000"), oneBid("001"), notice(DAY, OTHER, "000"));
    doThrow(new IllegalStateException("계산 실패")).when(updater).update(NTS);

    // When
    round.runOnce();

    // Then
    Map<String, Object> row =
        jdbc.queryForMap("SELECT * FROM collect_log WHERE range_end = ?", NOW);
    assertThat(row.get("STATUS")).isEqualTo("SUCCESS");
    assertThat(row.get("INSERTED_COUNT")).isEqualTo(3);
    assertThat(row.get("UPDATED_COUNT")).isEqualTo(0);
    assertThat(row.get("FAILED_COUNT")).isEqualTo(0);
    verify(updater).update(NTS); // 계산을 시도했는데도 그렇다
  }

  // 4
  @Test
  void 계산이_예외여도_구간_결과_값은_계산이_없을_때와_같다() {
    // Given
    stubPage(oneBid("000"), oneBid("001"), notice(DAY, OTHER, "000"));
    doThrow(new IllegalStateException("계산 실패")).when(updater).update(NTS);

    // When
    IngestResult result = ingestor.ingest(RANGE);

    // Then
    assertThat(result).isEqualTo(new IngestResult(1, 3, 0, 3, 0));
    verify(updater).update(NTS);
  }

  // 5 (회귀 보호: 지금도 예외가 그대로 나가고 계산이 없으므로 처음부터 통과)
  @Test
  void 저장이_예외면_계산하지_않고_그_예외가_그대로_나간다() {
    // Given
    stubPage(oneBid("000"));
    DataIntegrityViolationException failure = new DataIntegrityViolationException("저장 실패");
    doThrow(failure).when(saver).save(any());

    // When / Then
    assertThatThrownBy(() -> ingestor.ingest(RANGE)).isSameAs(failure);
    verifyNoInteractions(updater);
  }

  // 5 (회귀 보호: 같은 이유로 처음부터 통과)
  @Test
  void 취소_반영이_예외면_계산하지_않고_그_예외가_그대로_나간다() {
    // Given
    stubPage(oneBid("000"));
    RuntimeException failure = new IllegalStateException("취소 반영 실패");
    doThrow(failure).when(noticeMapper).markCanceledNotices();

    // When / Then
    assertThatThrownBy(() -> ingestor.ingest(RANGE)).isSameAs(failure);
    assertThat(count("bid_notice")).isEqualTo(1);
    verifyNoInteractions(updater);
  }
}
