package com.ssafy.bidalarm.prespec.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import com.ssafy.bidalarm.bid.service.CollectRange;
import com.ssafy.bidalarm.global.client.G2bPreSpecClient;
import java.time.LocalDateTime;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** FR-DATA-09.5 구간 하나 받기 → 정제 → 저장. 가짜 Client + H2. */
@SpringBootTest
class PreSpecRangeIngestorTest {

  private static final CollectRange RANGE =
      CollectRange.of(LocalDateTime.of(2026, 11, 25, 14, 0), LocalDateTime.of(2026, 12, 2, 14, 0));

  @Autowired PreSpecRangeIngestor ingestor;
  @Autowired DataSource dataSource;
  @MockitoBean G2bPreSpecClient client;

  JdbcTemplate jdbc;

  @BeforeEach
  void setUp() {
    jdbc = new JdbcTemplate(dataSource);
    clean();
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
  }

  // 케이스 9
  @Test
  void 구간을_직접_주면_호출_수_저장_수_건너뜀_수를_돌려준다() {
    // Given: 샘플 10건

    // When
    PreSpecIngestResult result = ingestor.ingest(RANGE);

    // Then
    assertThat(result).isEqualTo(new PreSpecIngestResult(1, 10, 0));
  }
}
