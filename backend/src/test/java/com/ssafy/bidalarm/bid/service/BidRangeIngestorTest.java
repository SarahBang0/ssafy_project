package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import com.ssafy.bidalarm.global.client.G2bBidClient;
import java.time.LocalDateTime;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** FR-DATA-01.5 구간 하나 받기 → 정제 → 저장 → 취소 반영. 가짜 Client + H2. */
@SpringBootTest
class BidRangeIngestorTest {

  private static final CollectRange RANGE =
      CollectRange.of(
          LocalDateTime.of(2026, 11, 30, 11, 30), LocalDateTime.of(2026, 11, 30, 14, 0));

  @Autowired BidRangeIngestor ingestor;
  @Autowired DataSource dataSource;
  @MockitoBean G2bBidClient client;

  JdbcTemplate jdbc;

  @BeforeEach
  void setUp() {
    jdbc = new JdbcTemplate(dataSource);
    clean();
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

  // 3
  @Test
  void 취소공고가_포함된_구간을_받으면_그_차수가_CANCELED가_되고_건수가_돌아온다() {
    // Given: 샘플 10건 (R26BK01766517 002 = 취소공고)
    // When
    IngestResult result = ingestor.ingest(RANGE);

    // Then
    String status =
        jdbc.queryForObject(
            "SELECT status FROM bid_notice WHERE bid_no = 'R26BK01766517' AND bid_ord = '002'",
            String.class);
    assertThat(status).isEqualTo("CANCELED");
    assertThat(result).isEqualTo(new IngestResult(1, 10, 0, 10, 0));
  }

  // 4
  @Test
  void 같은_구간을_두_번_받아도_bid_notice_행_수가_같다() {
    // Given
    ingestor.ingest(RANGE);
    Integer first = jdbc.queryForObject("SELECT COUNT(*) FROM bid_notice", Integer.class);

    // When
    ingestor.ingest(RANGE);

    // Then
    Integer second = jdbc.queryForObject("SELECT COUNT(*) FROM bid_notice", Integer.class);
    assertThat(first).isEqualTo(10);
    assertThat(second).isEqualTo(first);
  }
}
