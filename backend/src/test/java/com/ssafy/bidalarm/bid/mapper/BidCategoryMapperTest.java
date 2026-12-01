package com.ssafy.bidalarm.bid.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.bid.domain.BidCategoryCount;
import java.time.LocalDateTime;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-BID-02.18 분류별 건수 조회. */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class BidCategoryMapperTest {

  private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 3, 10, 0);
  private static final String SW = "SW 및 시스템 개발";
  private static final String RENT = "임대";
  private static final String X = "X";
  private static final String Y = "Y";
  private static final String BEFORE_CLOSE = "2026-12-10 10:00:00";

  @Autowired BidCategoryMapper mapper;
  @Autowired DataSource dataSource;

  BidNoticeFixture fixture;

  @BeforeEach
  void setUp() {
    JdbcTemplate jdbc = new JdbcTemplate(dataSource);
    jdbc.update("DELETE FROM bid_notice");
    jdbc.update("DELETE FROM bid");
    fixture = new BidNoticeFixture(dataSource);
  }

  @Test
  @DisplayName("1. 마감 전·정각·마감일 없음만 세고 마감 지난 공고는 뺀다")
  void 마감이_지난_공고는_건수에서_빠진다() {
    fixture.insertCategorized("B1", "000", "ACTIVE", X, SW, "2026-12-04 10:00:00");
    fixture.insertCategorized("B2", "000", "ACTIVE", X, SW, "2026-12-05 10:00:00");
    fixture.insertCategorized("B3", "000", "ACTIVE", X, SW, "2026-12-03 10:00:00");
    fixture.insertCategorized("B4", "000", "ACTIVE", X, SW, null);
    fixture.insertCategorized("B5", "000", "ACTIVE", X, SW, "2026-12-03 09:59:59");

    assertThat(mapper.countByCategory(NOW)).containsExactly(new BidCategoryCount(X, SW, 4));
  }

  @Test
  @DisplayName("2. 공고가 전부 마감됐어도 분류는 0건으로 나온다")
  void 전부_마감된_분류는_0건_행으로_나온다() {
    fixture.insertCategorized("B1", "000", "ACTIVE", Y, RENT, "2026-12-02 10:00:00");

    assertThat(mapper.countByCategory(NOW)).containsExactly(new BidCategoryCount(Y, RENT, 0));
  }

  @Test
  @DisplayName("3. 한 공고의 두 차수가 같은 분류여도 1건으로 센다")
  void 같은_분류의_두_차수는_한_건이다() {
    fixture.insertCategorized("B1", "000", "ACTIVE", X, SW, BEFORE_CLOSE);
    fixture.insertCategorized("B1", "001", "ACTIVE", X, SW, BEFORE_CLOSE);

    assertThat(mapper.countByCategory(NOW)).containsExactly(new BidCategoryCount(X, SW, 1));
  }

  @Test
  @DisplayName("4. 차수마다 분류가 다르면 최신 차수의 분류로만 센다")
  void 최신_차수의_분류로만_센다() {
    fixture.insertCategorized("B1", "000", "ACTIVE", X, "A", BEFORE_CLOSE);
    fixture.insertCategorized("B1", "001", "ACTIVE", X, "B", BEFORE_CLOSE);

    assertThat(mapper.countByCategory(NOW)).containsExactly(new BidCategoryCount(X, "B", 1));
  }

  @Test
  @DisplayName("5. 최신 차수가 취소 공고면 이전 차수가 정상이어도 분류에 안 나온다")
  void 최신_차수가_취소면_분류에_안_나온다() {
    fixture.insertCategorized("B1", "000", "ACTIVE", Y, RENT, BEFORE_CLOSE);
    fixture.insertCategorized("B1", "001", "CANCELED", Y, RENT, BEFORE_CLOSE);
    fixture.insertCategorized("B2", "000", "ACTIVE", X, SW, BEFORE_CLOSE);

    assertThat(mapper.countByCategory(NOW)).containsExactly(new BidCategoryCount(X, SW, 1));
  }

  @Test
  @DisplayName("6. 최신 차수의 중분류가 NULL이면 이전 차수에 중분류가 있어도 안 나온다")
  void 최신_차수의_중분류가_NULL이면_안_나온다() {
    fixture.insertCategorized("B1", "000", "ACTIVE", Y, RENT, BEFORE_CLOSE);
    fixture.insertCategorized("B1", "001", "ACTIVE", Y, null, BEFORE_CLOSE);
    fixture.insertCategorized("B2", "000", "ACTIVE", X, SW, BEFORE_CLOSE);

    assertThat(mapper.countByCategory(NOW)).containsExactly(new BidCategoryCount(X, SW, 1));
  }

  @Test
  @DisplayName("7. 중분류가 NULL인 행은 빠지고 대분류만 NULL인 행은 대분류 null로 나온다")
  void 대분류가_NULL이어도_중분류가_있으면_나온다() {
    fixture.insertCategorized("B1", "000", "ACTIVE", "Z", null, BEFORE_CLOSE);
    fixture.insertCategorized("B2", "000", "ACTIVE", null, "기타 용역", BEFORE_CLOSE);

    assertThat(mapper.countByCategory(NOW)).containsExactly(new BidCategoryCount(null, "기타 용역", 1));
  }

  @Test
  @DisplayName("8. 대분류·중분류 짝마다 따로 세고 대소문자가 다르면 다른 분류다")
  void 분류_짝마다_따로_센다() {
    fixture.insertCategorized("B1", "000", "ACTIVE", X, RENT, BEFORE_CLOSE);
    fixture.insertCategorized("B2", "000", "ACTIVE", Y, RENT, BEFORE_CLOSE);
    fixture.insertCategorized("B3", "000", "ACTIVE", X, SW, BEFORE_CLOSE);
    fixture.insertCategorized("B4", "000", "ACTIVE", X, "sw 및 시스템 개발", BEFORE_CLOSE);

    List<BidCategoryCount> result = mapper.countByCategory(NOW);

    assertThat(result)
        .containsExactlyInAnyOrder(
            new BidCategoryCount(X, RENT, 1),
            new BidCategoryCount(Y, RENT, 1),
            new BidCategoryCount(X, SW, 1),
            new BidCategoryCount(X, "sw 및 시스템 개발", 1));
  }

  @Test
  @DisplayName("9. 공고가 하나도 없으면 빈 목록이다")
  void 공고가_없으면_빈_목록이다() {
    assertThat(mapper.countByCategory(NOW)).isEmpty();
  }
}
