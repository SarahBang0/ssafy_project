package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.bidalarm.agency.service.AgencySaver;
import com.ssafy.bidalarm.global.client.G2bBidClient;
import java.time.LocalDateTime;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

/** FR-REVIEW-01.1 기관 저장이 실패해도 공고 저장·취소 반영·변경 계산은 그대로다 (수용 기준 4). */
@SpringBootTest
@ExtendWith(OutputCaptureExtension.class)
class BidRangeIngestorAgencyFailureTest {

  private static final CollectRange RANGE =
      CollectRange.of(
          LocalDateTime.of(2026, 11, 30, 11, 30), LocalDateTime.of(2026, 11, 30, 14, 0));

  @Autowired BidRangeIngestor ingestor;
  @Autowired DataSource dataSource;
  @MockitoBean G2bBidClient client;
  @MockitoBean AgencySaver agencySaver;
  @MockitoSpyBean BidChangeBatch changeBatch;

  JdbcTemplate jdbc;

  @BeforeEach
  void setUp() {
    jdbc = new JdbcTemplate(dataSource);
    clean();
    when(client.fetchPage(anyString(), anyString(), anyInt(), anyInt()))
        .thenReturn(BidSampleFixture.samplePage());
    doThrow(new IllegalStateException("기관 저장 실패(테스트)")).when(agencySaver).saveNew(any());
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM bid_notice");
    jdbc.update("DELETE FROM bid");
    jdbc.update("DELETE FROM collect_log");
    jdbc.update("DELETE FROM agency");
  }

  // 7
  @Test
  void 기관_저장이_예외여도_공고는_모두_저장되고_취소_반영_변경_계산이_진행되며_ERROR_로그가_한_줄_남는다(CapturedOutput output) {
    // Given: 기관 저장이 예외를 던진다 (setUp)
    // When
    IngestResult result = ingestor.ingest(RANGE);

    // Then
    assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM bid_notice", Integer.class)).isEqualTo(10);
    assertThat(
            jdbc.queryForObject(
                "SELECT status FROM bid_notice WHERE bid_no = 'R26BK01766517' AND bid_ord = '002'",
                String.class))
        .isEqualTo("CANCELED");
    verify(changeBatch).updateAll(any());
    assertThat(result).isEqualTo(new IngestResult(1, 10, 0, 10, 0));
    long errorLines = output.getOut().lines().filter(line -> line.contains(" ERROR ")).count();
    assertThat(errorLines).isEqualTo(1);
  }
}
