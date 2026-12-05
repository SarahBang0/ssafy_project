package com.ssafy.bidalarm.bid.service;

import static com.ssafy.bidalarm.bid.service.BidChangeIngestCallTest.oneBid;
import static com.ssafy.bidalarm.bid.service.BidChangeIngestCallTest.page;
import static com.ssafy.bidalarm.bid.service.BidChangeIngestCallTest.with;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import com.ssafy.bidalarm.global.client.G2bBidClient;
import com.ssafy.bidalarm.global.client.G2bBidNotice;
import java.time.LocalDateTime;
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

/** FR-DATA-06.4 받은 뒤 자동 계산: 실제 계산 결과. 가짜 Client + H2. 커밋하는 테스트라 @Transactional을 쓰지 않는다. */
@SpringBootTest
class BidChangeAfterIngestTest {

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
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM bid_notice");
    jdbc.update("DELETE FROM bid");
    jdbc.update("DELETE FROM collect_log");
  }

  private void receive(G2bBidNotice... items) {
    when(client.fetchPage(anyString(), anyString(), anyInt(), anyInt())).thenReturn(page(items));
    ingestor.ingest(RANGE);
  }

  private int changeCount() {
    return jdbc.queryForObject("SELECT COUNT(*) FROM bid_change", Integer.class);
  }

  private List<Map<String, Object>> changeRows() {
    return jdbc.queryForList(
        "SELECT id, bid_no, bid_ord, prev_bid_ord, change_type, old_value, new_value, changed_at"
            + " FROM bid_change ORDER BY id");
  }

  // 2
  @Test
  void 다른_회차에서_001을_받으면_그때_변경_6건이_생긴다() {
    // Given: 첫 회차에서 000만 받음
    receive(oneBid("000"));
    assertThat(changeCount()).isZero();

    // When: 다음 회차에서 001을 받음
    receive(oneBid("001"));

    // Then
    List<Map<String, Object>> rows = changeRows();
    assertThat(rows).hasSize(6);
    assertThat(rows).allSatisfy(r -> assertThat(r.get("BID_NO")).isEqualTo("R26BK01736987"));
  }

  // 3 (회귀 보호: 지금은 계산이 없어 처음부터 통과. 계산을 취소 반영 앞에 두면 실패한다)
  @Test
  void 이번에_취소공고로_온_차수는_비교에서_빠져_변경_행이_없다() {
    // Given: 000과 값이 다른 취소공고 001 (마감 없음)
    G2bBidNotice canceled = with(with(oneBid("001"), "ntceKindNm", "취소공고"), "bidClseDt", null);

    // When
    receive(oneBid("000"), canceled);

    // Then
    assertThat(changeCount()).isZero();
  }

  // 4 (바깥에 트랜잭션이 생기면 UnexpectedRollbackException으로 수집까지 실패한다)
  @Test
  void 실제_계산_하나가_실패해도_수집은_예외_없이_끝나고_나머지_공고의_변경_행이_남는다() {
    // Given: 앞 공고는 001의 원문을 읽지 못해 계산이 실패하고, 뒤 공고는 정상
    String broken = "R26BK00000001";
    String normal = "R26BK00000002";
    G2bBidNotice unreadable =
        new G2bBidNotice(with(oneBid("001"), "bidNtceNo", broken).fields(), "\"문자열\"");

    // When / Then
    assertThatCode(
            () ->
                receive(
                    with(oneBid("000"), "bidNtceNo", broken),
                    unreadable,
                    with(oneBid("000"), "bidNtceNo", normal),
                    with(oneBid("001"), "bidNtceNo", normal)))
        .doesNotThrowAnyException();
    assertThat(changeRows())
        .hasSize(6)
        .allSatisfy(r -> assertThat(r.get("BID_NO")).isEqualTo(normal));
  }

  // 6
  @Test
  void 같은_구간을_두_번_받아도_변경_행이_id까지_같다() {
    // Given: 한 번 받아 6건이 생김
    receive(oneBid("000"), oneBid("001"));
    List<Map<String, Object>> first = changeRows();
    assertThat(first).hasSize(6);

    // When
    receive(oneBid("000"), oneBid("001"));

    // Then
    assertThat(changeRows()).isEqualTo(first);
  }
}
