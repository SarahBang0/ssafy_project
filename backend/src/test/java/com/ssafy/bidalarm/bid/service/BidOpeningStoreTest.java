package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ssafy.bidalarm.bid.domain.BidOpeningResult;
import com.ssafy.bidalarm.bid.domain.BidOpeningRow;
import com.ssafy.bidalarm.bid.domain.BidOpeningStatus;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * FR-BID-07.2 개찰결과 저장소. 테스트 트랜잭션에 묶지 않는다(케이스 6에서 Store의 {@code @Transactional}이 실제로 되돌리는지 봐야 해서).
 * 그래서 앞뒤로 직접 지운다.
 */
@SpringBootTest
class BidOpeningStoreTest {

  private static final String A = "R26BK00000001";
  private static final String B = "R26BK00000002";
  private static final LocalDateTime T1 = LocalDateTime.of(2026, 12, 14, 11, 20, 0);
  private static final LocalDateTime T2 = LocalDateTime.of(2026, 12, 14, 15, 0, 0);

  @Autowired BidOpeningStore store;
  @Autowired JdbcTemplate jdbc;

  @BeforeEach
  @AfterEach
  void clean() {
    jdbc.update("DELETE FROM bid_opening_row");
    jdbc.update("DELETE FROM bid_opening_result");
  }

  private static BidOpeningRow row(int rank, String company) {
    return new BidOpeningRow(
        rank, company, "1234567890", 1000L * rank, new BigDecimal("88.201"), "비고");
  }

  @Test
  void 저장한_적_없는_공고번호는_빈_Optional이다() {
    // Given 저장 없음
    // When
    var found = store.find(A);
    // Then
    assertThat(found).isEmpty();
  }

  @Test
  void OK로_저장한_줄_셋을_저장_순서와_값_그대로_읽는다() {
    // Given
    var nullRow = new BidOpeningRow(null, "무순위", null, null, null, null);
    List<BidOpeningRow> rows = List.of(row(1, "가업체"), row(2, "나업체"), nullRow);
    store.replace(A, BidOpeningStatus.OK, T1, rows);

    // When
    BidOpeningResult result = store.find(A).orElseThrow();

    // Then
    assertThat(result.status()).isEqualTo(BidOpeningStatus.OK);
    assertThat(result.fetchedAt()).isEqualTo(T1);
    assertThat(result.rows()).hasSize(3);
    assertThat(result.rows().get(0).companyName()).isEqualTo("가업체");
    assertThat(result.rows().get(0).rank()).isEqualTo(1);
    assertThat(result.rows().get(0).businessNo()).isEqualTo("1234567890");
    assertThat(result.rows().get(0).bidAmount()).isEqualTo(1000L);
    assertThat(result.rows().get(0).bidRate()).isEqualByComparingTo("88.201");
    assertThat(result.rows().get(0).remark()).isEqualTo("비고");
    assertThat(result.rows().get(1).companyName()).isEqualTo("나업체");
    assertThat(result.rows().get(2))
        .isEqualTo(new BidOpeningRow(null, "무순위", null, null, null, null));
  }

  @Test
  void EMPTY로_줄_없이_저장하면_상태_EMPTY와_빈_목록으로_읽는다() {
    // Given
    store.replace(A, BidOpeningStatus.EMPTY, T1, List.of());

    // When
    var found = store.find(A);

    // Then
    assertThat(found).isPresent();
    assertThat(found.get().status()).isEqualTo(BidOpeningStatus.EMPTY);
    assertThat(found.get().rows()).isEmpty();
  }

  @Test
  void 같은_공고번호를_다시_저장하면_줄과_시각이_바뀌고_머리는_하나다() {
    // Given
    store.replace(A, BidOpeningStatus.OK, T1, List.of(row(1, "가"), row(2, "나"), row(3, "다")));

    // When
    store.replace(A, BidOpeningStatus.OK, T2, List.of(row(1, "새업체")));

    // Then
    BidOpeningResult result = store.find(A).orElseThrow();
    assertThat(result.rows()).hasSize(1);
    assertThat(result.rows().get(0).companyName()).isEqualTo("새업체");
    assertThat(result.fetchedAt()).isEqualTo(T2);
    Integer heads =
        jdbc.queryForObject(
            "SELECT COUNT(*) FROM bid_opening_result WHERE bid_no = ?", Integer.class, A);
    assertThat(heads).isEqualTo(1);
  }

  @Test
  void A만_다시_저장해도_B는_그대로다() {
    // Given
    store.replace(A, BidOpeningStatus.OK, T1, List.of(row(1, "A업체")));
    store.replace(B, BidOpeningStatus.OK, T1, List.of(row(1, "B업체"), row(2, "B둘째")));

    // When
    store.replace(A, BidOpeningStatus.OK, T2, List.of(row(1, "A새업체")));

    // Then
    BidOpeningResult b = store.find(B).orElseThrow();
    assertThat(b.fetchedAt()).isEqualTo(T1);
    assertThat(b.rows()).hasSize(2);
    assertThat(b.rows().get(0).companyName()).isEqualTo("B업체");
  }

  @Test
  void 다시_저장하다_줄이_칸에_안_들어가면_예외가_나고_이전_저장분이_그대로다() {
    // Given
    store.replace(A, BidOpeningStatus.OK, T1, List.of(row(1, "이전업체")));
    var tooLong =
        new BidOpeningRow(1, "넘치는업체", "12345678901", 1000L, new BigDecimal("88.201"), null);

    // When
    assertThatThrownBy(() -> store.replace(A, BidOpeningStatus.OK, T2, List.of(tooLong)))
        .isInstanceOf(RuntimeException.class);

    // Then
    BidOpeningResult result = store.find(A).orElseThrow();
    assertThat(result.fetchedAt()).isEqualTo(T1);
    assertThat(result.rows()).hasSize(1);
    assertThat(result.rows().get(0).companyName()).isEqualTo("이전업체");
  }
}
