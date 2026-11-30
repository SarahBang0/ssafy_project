package com.ssafy.bidalarm.bid.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.service.ClosingSoonBidReader;
import com.ssafy.bidalarm.bid.service.HomeSection;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-BID-01.3 마감 임박(D-3 이내) 공고 조회. */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class HomeBidMapperClosingSoonTest {

  private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 3, 10, 0);
  private static final LocalDateTime END_EXCLUSIVE = LocalDateTime.of(2026, 12, 7, 0, 0);

  private static final String A = "R26BK00000001";
  private static final String B = "R26BK00000002";

  @Autowired HomeBidMapper mapper;
  @Autowired DataSource dataSource;

  BidNoticeFixture fixture;

  @BeforeEach
  void setUp() {
    JdbcTemplate jdbc = new JdbcTemplate(dataSource);
    jdbc.update("DELETE FROM bid_notice");
    jdbc.update("DELETE FROM bid");
    fixture = new BidNoticeFixture(dataSource);
  }

  private List<BidNotice> items(int limit) {
    return mapper.findClosingSoon(NOW, END_EXCLUSIVE, limit);
  }

  private long count() {
    return mapper.countClosingSoon(NOW, END_EXCLUSIVE);
  }

  private List<String> bidNos(List<BidNotice> list) {
    return list.stream().map(BidNotice::getBidNo).toList();
  }

  @Test
  void 마감이_지금_이상인_공고만_나오고_이미_지난_공고는_빠진다() {
    fixture.insertTimed(A, "000", "ACTIVE", null, "2026-12-03 10:00:00");
    fixture.insertTimed(B, "000", "ACTIVE", null, "2026-12-03 09:59:59");

    assertThat(bidNos(items(6))).containsExactly(A);
    assertThat(count()).isEqualTo(1);
  }

  @Test
  void 마감이_D3_끝_직전이면_나오고_D4_0시면_빠진다() {
    fixture.insertTimed(A, "000", "ACTIVE", null, "2026-12-06 23:59:59");
    fixture.insertTimed(B, "000", "ACTIVE", null, "2026-12-07 00:00:00");

    assertThat(bidNos(items(6))).containsExactly(A);
    assertThat(count()).isEqualTo(1);
  }

  @Test
  void 마감이_NULL이면_예외_없이_나오지_않는다() {
    fixture.insertTimed(A, "000", "ACTIVE", null, null);

    assertThat(items(6)).isEmpty();
    assertThat(count()).isZero();
  }

  @Test
  void 최신_차수의_마감이_범위_밖이면_이전_차수_마감이_임박해도_나오지_않는다() {
    fixture.insertTimed(A, "000", "ACTIVE", null, "2026-12-04 10:00:00");
    fixture.insertTimed(A, "001", "ACTIVE", null, "2026-12-20 10:00:00");

    assertThat(items(6)).isEmpty();
    assertThat(count()).isZero();
  }

  @Test
  void 최신_차수의_마감이_임박이면_나오고_행은_최신_차수다() {
    fixture.insertTimed(A, "000", "ACTIVE", null, "2026-12-20 10:00:00");
    fixture.insertTimed(A, "001", "ACTIVE", null, "2026-12-04 10:00:00");

    List<BidNotice> result = items(6);

    assertThat(bidNos(result)).containsExactly(A);
    assertThat(result.get(0).getBidOrd()).isEqualTo("001");
    assertThat(count()).isEqualTo(1);
  }

  @Test
  void 최신_차수가_취소면_이전_차수가_ACTIVE여도_나오지_않는다() {
    fixture.insertTimed(A, "000", "ACTIVE", null, "2026-12-04 10:00:00");
    fixture.insertTimed(A, "001", "CANCELED", null, "2026-12-04 10:00:00");

    assertThat(items(6)).isEmpty();
    assertThat(count()).isZero();
  }

  @Test
  void 마감이_빠른_순_같으면_공고번호_오름차순으로_나온다() {
    fixture.insertTimed(A, "000", "ACTIVE", null, "2026-12-05 00:00:00");
    fixture.insertTimed("R26BK00000003", "000", "ACTIVE", null, "2026-12-04 18:00:00");
    fixture.insertTimed(B, "000", "ACTIVE", null, "2026-12-04 18:00:00");

    assertThat(bidNos(items(6))).containsExactly(B, "R26BK00000003", A);
  }

  @Test
  void 상한_6이면_정렬한_앞_6건만_나오고_건수는_전체_8이다() {
    for (int i = 1; i <= 8; i++) {
      fixture.insertTimed(
          String.format("R26BK0000010%d", i),
          "000",
          "ACTIVE",
          null,
          String.format("2026-12-04 0%d:00:00", i));
    }
    fixture.insertTimed("R26BK00000200", "000", "CANCELED", null, "2026-12-04 00:30:00");
    fixture.insertTimed("R26BK00000201", "000", "ACTIVE", null, "2026-12-03 09:00:00");

    assertThat(bidNos(items(6)))
        .containsExactly(
            "R26BK00000101",
            "R26BK00000102",
            "R26BK00000103",
            "R26BK00000104",
            "R26BK00000105",
            "R26BK00000106");
    assertThat(count()).isEqualTo(8);
  }

  @Test
  void 마감_임박_공고가_없으면_빈_목록과_건수_0이다() {
    assertThat(items(6)).isEmpty();
    assertThat(count()).isZero();
  }

  @Test
  void 시계가_KST_자정이면_오늘_0시_이후_D3_끝_직전까지의_마감만_나온다() {
    Clock clock = Clock.fixed(Instant.parse("2026-12-03T15:00:00Z"), ZoneOffset.UTC);
    fixture.insertTimed(A, "000", "ACTIVE", null, "2026-12-03 23:59:59");
    fixture.insertTimed(B, "000", "ACTIVE", null, "2026-12-04 00:00:00");
    fixture.insertTimed("R26BK00000003", "000", "ACTIVE", null, "2026-12-07 23:59:59");
    fixture.insertTimed("R26BK00000004", "000", "ACTIVE", null, "2026-12-08 00:00:00");

    HomeSection section = new ClosingSoonBidReader(clock, mapper).read(6);

    assertThat(bidNos(section.items())).containsExactly(B, "R26BK00000003");
    assertThat(section.totalCount()).isEqualTo(2);
  }
}
