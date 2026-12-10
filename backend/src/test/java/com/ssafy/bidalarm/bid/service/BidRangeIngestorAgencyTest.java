package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import com.ssafy.bidalarm.bid.service.AgencyPageFixture.Item;
import com.ssafy.bidalarm.global.client.G2bBidClient;
import com.ssafy.bidalarm.global.client.G2bBidPage;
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

/** FR-REVIEW-01.1 공고를 받을 때 새 수요기관을 agency에 넣는다. 가짜 Client + H2. */
@SpringBootTest
class BidRangeIngestorAgencyTest {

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

  /** 커밋하는 테스트라 같은 H2를 쓰는 다른 테스트에 행을 남기지 않는다. */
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

  private void receive(G2bBidPage page) {
    when(client.fetchPage(anyString(), anyString(), anyInt(), anyInt())).thenReturn(page);
    ingestor.ingest(RANGE);
  }

  private List<Map<String, Object>> agencies() {
    return jdbc.queryForList("SELECT code, name FROM agency ORDER BY id");
  }

  private int noticeCount() {
    return jdbc.queryForObject("SELECT COUNT(*) FROM bid_notice", Integer.class);
  }

  // 1
  @Test
  void 새_수요기관_코드의_공고를_받으면_agency에_코드와_이름이_한_행_생기고_공고도_저장된다() {
    // Given: agency가 비어 있다
    // When
    receive(AgencyPageFixture.page(new Item("N1", "1230000", "가기관")));

    // Then
    assertThat(agencies()).containsExactly(Map.of("code", "1230000", "name", "가기관"));
    assertThat(noticeCount()).isEqualTo(1);
  }

  // 2
  @Test
  void 이미_있는_코드에_다른_이름의_공고가_오면_행도_이름도_그대로다() {
    // Given
    jdbc.update("INSERT INTO agency (code, name) VALUES ('1230000', '옛 이름')");

    // When: 같은 회차에 정상 새 코드(E1) 공고도 섞여 있다
    receive(AgencyPageFixture.page(new Item("N1", "1230000", "새 이름"), new Item("N2", "E1", "새기관")));

    // Then: 옛 이름은 그대로고, 새 코드(E1)는 들어갔다
    assertThat(agencies())
        .containsExactly(
            Map.of("code", "1230000", "name", "옛 이름"), Map.of("code", "E1", "name", "새기관"));
  }

  // 3
  @Test
  void 한_회차에_같은_새_코드가_두_번_나오면_행은_하나고_먼저_나온_이름이_남는다() {
    // Given / When
    receive(AgencyPageFixture.page(new Item("N1", "B1", "첫째"), new Item("N2", "B1", "둘째")));

    // Then
    assertThat(agencies()).containsExactly(Map.of("code", "B1", "name", "첫째"));
  }

  // 4
  @Test
  void 코드가_NULL_빈값_공백뿐인_공고는_agency에_행을_만들지_않고_공고는_저장된다() {
    // Given / When (정상 새 코드 공고 A1을 섞는다)
    receive(
        AgencyPageFixture.page(
            new Item("N1", null, "이름1"),
            new Item("N2", "", "이름2"),
            new Item("N3", "   ", "이름3"),
            new Item("N4", "A1", "정상기관")));

    // Then: 빈 코드 3개는 행이 없고(정상 코드 A1만 있다) 그 공고 3개는 저장된다
    assertThat(agencies()).containsExactly(Map.of("code", "A1", "name", "정상기관"));
    assertThat(
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM bid_notice WHERE bid_no IN ('N1', 'N2', 'N3')",
                Integer.class))
        .isEqualTo(3);
  }

  // 5
  @Test
  void 이름이_NULL이면_이름을_코드로_채워_넣는다() {
    // Given / When
    receive(AgencyPageFixture.page(new Item("N1", "C1", null)));

    // Then
    assertThat(agencies()).containsExactly(Map.of("code", "C1", "name", "C1"));
  }

  // 8
  // 주의: H2는 원래 대소문자를 구분하므로 이 테스트는 MySQL의 utf8mb4_bin을 증명하지 않는다.
  // MySQL(로컬 DB)에서 ABC와 abc가 두 행인지 한 번 직접 확인한다 (수용 기준 5, TDD 기록에 적는다).
  @Test
  void 대소문자만_다른_코드_ABC와_abc는_두_행이다() {
    // Given / When
    receive(AgencyPageFixture.page(new Item("N1", "ABC", "대문자"), new Item("N2", "abc", "소문자")));

    // Then
    assertThat(agencies())
        .containsExactly(
            Map.of("code", "ABC", "name", "대문자"), Map.of("code", "abc", "name", "소문자"));
  }

  // 9
  @Test
  void 필수값이_없어_건너뛴_공고의_코드는_agency에_넣지_않는다() {
    // Given: 첫 공고는 정상(A1), 둘째는 공고번호가 없어 건너뜀(D1)
    // When
    receive(AgencyPageFixture.page(new Item("N1", "A1", "정상기관"), new Item(null, "D1", "건너뜀")));

    // Then: 저장된 공고의 코드(A1)는 들어가고 건너뛴 공고의 코드(D1)는 없다
    assertThat(agencies()).containsExactly(Map.of("code", "A1", "name", "정상기관"));
  }
}
