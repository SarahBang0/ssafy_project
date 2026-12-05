package com.ssafy.bidalarm.prespec.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import com.ssafy.bidalarm.bid.service.CollectRange;
import com.ssafy.bidalarm.global.client.G2bCallException;
import com.ssafy.bidalarm.global.client.G2bPreSpec;
import com.ssafy.bidalarm.global.client.G2bPreSpecClient;
import com.ssafy.bidalarm.global.client.G2bPreSpecPage;
import com.ssafy.bidalarm.global.client.G2bRetrySleeper;
import com.ssafy.bidalarm.global.collect.CollectTally;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
  @MockitoBean G2bRetrySleeper sleeper;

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
    assertThat(result).isEqualTo(new PreSpecIngestResult(1, 10, 0, 10, 0));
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

  // 05.6-8
  @Test
  void 구간을_누적기와_받으면_재시도_수와_신규_변경_실패를_쌓고_결과에_신규_변경이_든다() {
    // Given: 샘플 10건을 한 번 받은 상태, 두 번째 받기는 호출 예외 3번 뒤 성공
    ingestor.ingest(RANGE);
    when(client.fetchPage(anyString(), anyString(), anyInt(), anyInt()))
        .thenThrow(
            new G2bCallException("실패1", null),
            new G2bCallException("실패2", null),
            new G2bCallException("실패3", null))
        .thenReturn(changedPage(2));
    CollectTally tally = new CollectTally();

    // When
    PreSpecIngestResult result = ingestor.ingest(RANGE, tally);

    // Then
    assertThat(result).isEqualTo(new PreSpecIngestResult(1, 9, 1, 0, 2));
    assertThat(tally.retryCount()).isEqualTo(3);
    assertThat(tally.inserted()).isZero();
    assertThat(tally.updated()).isEqualTo(2);
    assertThat(tally.failed()).isEqualTo(1);
  }

  // 05.6-9
  @Test
  void 호출_예외가_4번_연속이면_마지막_예외를_던지고_누적기는_재시도_3_건수_0이다() {
    G2bCallException e1 = new G2bCallException("실패1", null);
    G2bCallException e2 = new G2bCallException("실패2", null);
    G2bCallException e3 = new G2bCallException("실패3", null);
    G2bCallException e4 = new G2bCallException("실패4", null);
    when(client.fetchPage(anyString(), anyString(), anyInt(), anyInt())).thenThrow(e1, e2, e3, e4);
    CollectTally tally = new CollectTally();

    assertThatThrownBy(() -> ingestor.ingest(RANGE, tally)).isSameAs(e4);

    assertThat(tally.retryCount()).isEqualTo(3);
    assertThat(tally.inserted()).isZero();
    assertThat(tally.updated()).isZero();
    assertThat(tally.failed()).isZero();
  }
}
