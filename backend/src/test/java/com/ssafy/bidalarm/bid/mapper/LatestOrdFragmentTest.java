package com.ssafy.bidalarm.bid.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.domain.BidStatus;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;

/** FR-DATA-02.1 최신 차수 규칙: 목록 쿼리에 끼우는 latestOrdOnly 조각 (별칭 bn). */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class LatestOrdFragmentTest {

  private static final String A = "R26BK01774687";
  private static final String B = "R26BK01773383";
  private static final String C = "R26BK01770001";

  @Autowired LatestOrdTestMapper mapper;
  @Autowired DataSource dataSource;

  BidNoticeFixture fixture;

  @BeforeEach
  void setUp() {
    fixture = new BidNoticeFixture(dataSource);
  }

  @Test
  void 공고_3개_중_차수가_여러_개인_공고는_최신_차수_한_행만_나온다() {
    fixture.insert(A, "000", "ACTIVE");
    fixture.insert(A, "001", "ACTIVE");
    fixture.insert(A, "002", "ACTIVE");
    fixture.insert(B, "000", "ACTIVE");
    fixture.insert(C, "000", "ACTIVE");

    List<BidNotice> result = mapper.findAllLatest();

    assertThat(result).hasSize(3);
    assertThat(result).extracting(BidNotice::getBidNo).doesNotHaveDuplicates();
    assertThat(result)
        .filteredOn(n -> n.getBidNo().equals(A))
        .extracting(BidNotice::getBidOrd)
        .containsExactly("002");
  }

  @Test
  void 최신_차수가_취소인_공고도_상태와_함께_목록에_나온다() {
    fixture.insert(A, "000", "ACTIVE");
    fixture.insert(A, "001", "CANCELED");
    fixture.insert(B, "000", "ACTIVE");

    List<BidNotice> result = mapper.findAllLatest();

    assertThat(result).hasSize(2);
    assertThat(result)
        .filteredOn(n -> n.getBidNo().equals(A))
        .extracting(BidNotice::getStatus)
        .containsExactly(BidStatus.CANCELED);
  }

  @Test
  void 최신_차수가_취소면_진행_조건을_붙였을_때_앞_차수가_대신_나오지_않는다() {
    fixture.insert(A, "001", "ACTIVE");
    fixture.insert(A, "002", "CANCELED");

    List<BidNotice> result = mapper.findAllLatestActive();

    assertThat(result).isEmpty();
  }

  @Test
  void 공고가_없으면_빈_목록이다() {
    List<BidNotice> result = mapper.findAllLatest();

    assertThat(result).isEmpty();
  }
}
