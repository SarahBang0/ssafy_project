package com.ssafy.bidalarm.bid.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.domain.BidStatus;
import java.time.LocalDateTime;
import java.util.Optional;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;

/** FR-DATA-02.1 최신 차수 규칙: 공고번호 하나의 최신 차수 한 행 찾기. */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class BidNoticeMapperTest {

  private static final String A = "R26BK01774687";
  private static final String B = "R26BK01773383";

  @Autowired BidNoticeMapper mapper;
  @Autowired DataSource dataSource;

  BidNoticeFixture fixture;

  @BeforeEach
  void setUp() {
    fixture = new BidNoticeFixture(dataSource);
  }

  @Test
  void 차수가_여러_개면_가장_큰_차수_행을_돌려주고_칸이_넣은_값대로_담긴다() {
    fixture.insertFull(A, "000", "처음 제목", 1_000_000L, 2_000_000L, "2026-12-01 10:00:00");
    fixture.insertFull(A, "001", "정정 제목", 3_000_000L, 4_000_000L, "2026-12-02 10:00:00");
    fixture.insertFull(A, "002", "최종 제목", 5_000_000L, 6_000_000L, "2026-12-03 10:00:00");

    Optional<BidNotice> result = mapper.findLatestByBidNo(A);

    assertThat(result).isPresent();
    BidNotice n = result.get();
    assertThat(n.getBidNo()).isEqualTo(A);
    assertThat(n.getBidOrd()).isEqualTo("002");
    assertThat(n.getTitle()).isEqualTo("최종 제목");
    assertThat(n.getEstimatedPrice()).isEqualTo(5_000_000L);
    assertThat(n.getBudgetAmount()).isEqualTo(6_000_000L);
    assertThat(n.getCloseAt()).isEqualTo(LocalDateTime.of(2026, 12, 3, 10, 0, 0));
    assertThat(n.getStatus()).isEqualTo(BidStatus.ACTIVE);
  }

  @Test
  void 차수가_하나뿐이면_그_행을_돌려준다() {
    fixture.insert(B, "000", "ACTIVE");

    Optional<BidNotice> result = mapper.findLatestByBidNo(B);

    assertThat(result).isPresent();
    assertThat(result.get().getBidOrd()).isEqualTo("000");
  }

  @Test
  void 없는_공고번호로_조회하면_빈_결과다() {
    fixture.insert(A, "000", "ACTIVE");

    Optional<BidNotice> result = mapper.findLatestByBidNo("R26BK00000000");

    assertThat(result).isEmpty();
  }

  @Test
  void 큰_차수를_먼저_넣고_작은_차수를_나중에_넣어도_큰_차수가_최신이다() {
    fixture.insert(A, "002", "ACTIVE");
    fixture.insert(A, "001", "ACTIVE");

    Optional<BidNotice> result = mapper.findLatestByBidNo(A);

    assertThat(result).isPresent();
    assertThat(result.get().getBidOrd()).isEqualTo("002");
  }

  @Test
  void 최신_차수가_취소공고면_취소_상태_그대로_돌려준다() {
    fixture.insert(A, "000", "ACTIVE");
    fixture.insert(A, "001", "ACTIVE");
    fixture.insert(A, "002", "CANCELED");

    Optional<BidNotice> result = mapper.findLatestByBidNo(A);

    assertThat(result).isPresent();
    assertThat(result.get().getBidOrd()).isEqualTo("002");
    assertThat(result.get().getStatus()).isEqualTo(BidStatus.CANCELED);
  }

  @Test
  void 차수가_009와_010이면_010이_최신이고_다른_공고_차수는_섞이지_않는다() {
    fixture.insert(A, "009", "ACTIVE");
    fixture.insert(A, "010", "ACTIVE");
    fixture.insert(B, "011", "ACTIVE");

    Optional<BidNotice> result = mapper.findLatestByBidNo(A);

    assertThat(result).isPresent();
    assertThat(result.get().getBidNo()).isEqualTo(A);
    assertThat(result.get().getBidOrd()).isEqualTo("010");
  }

  @Test
  void 앞_차수가_취소여도_뒤_차수가_진행이면_뒤_차수와_ACTIVE를_돌려준다() {
    fixture.insert(A, "001", "CANCELED");
    fixture.insert(A, "002", "ACTIVE");

    Optional<BidNotice> result = mapper.findLatestByBidNo(A);

    assertThat(result).isPresent();
    assertThat(result.get().getBidOrd()).isEqualTo("002");
    assertThat(result.get().getStatus()).isEqualTo(BidStatus.ACTIVE);
  }

  @Test
  void 공고번호가_null_빈문자열_공백이면_예외_없이_빈_결과다() {
    fixture.insert(A, "000", "ACTIVE");

    assertThat(mapper.findLatestByBidNo(null)).isEmpty();
    assertThat(mapper.findLatestByBidNo("")).isEmpty();
    assertThat(mapper.findLatestByBidNo("  ")).isEmpty();
  }

  @Test
  void 차수가_여러_개면_최신_차수_행의_공고일시를_돌려준다() {
    fixture.insertTimed(A, "000", "ACTIVE", "2026-12-01 10:00:00", null);
    fixture.insertTimed(A, "001", "ACTIVE", "2026-12-05 14:00:00", null);

    Optional<BidNotice> result = mapper.findLatestByBidNo(A);

    assertThat(result).isPresent();
    assertThat(result.get().getBidOrd()).isEqualTo("001");
    assertThat(result.get().getNoticedAt()).isEqualTo(LocalDateTime.of(2026, 12, 5, 14, 0, 0));
  }
}
