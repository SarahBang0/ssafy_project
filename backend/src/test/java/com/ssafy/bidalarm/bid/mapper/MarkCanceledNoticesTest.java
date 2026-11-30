package com.ssafy.bidalarm.bid.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-DATA-02.2 취소공고 차수를 CANCELED로 반영. */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class MarkCanceledNoticesTest {

  private static final String CANCEL_KIND = "취소공고";
  private static final String N1 = "R26BK01766517";
  private static final String N2 = "R26BK01771003";
  private static final String CHANGED = "R26BK01774687";
  private static final String RENOTICE = "R26BK01774266";

  @Autowired BidNoticeMapper mapper;
  @Autowired DataSource dataSource;

  BidNoticeFixture fixture;
  JdbcTemplate jdbc;

  @BeforeEach
  void setUp() {
    fixture = new BidNoticeFixture(dataSource);
    jdbc = new JdbcTemplate(dataSource);
  }

  private String statusOf(String bidNo, String bidOrd) {
    return jdbc.queryForObject(
        "SELECT status FROM bid_notice WHERE bid_no = ? AND bid_ord = ?",
        String.class,
        bidNo,
        bidOrd);
  }

  @Test
  void 취소공고_행은_CANCELED가_되고_바뀐_행_수를_돌려준다() {
    fixture.insertWithKind(N1, "002", "ACTIVE", CANCEL_KIND);
    fixture.insertWithKind(N2, "001", "ACTIVE", CANCEL_KIND);

    int changed = mapper.markCanceledNotices();

    assertThat(changed).isEqualTo(2);
    assertThat(statusOf(N1, "002")).isEqualTo("CANCELED");
    assertThat(statusOf(N2, "001")).isEqualTo("CANCELED");
  }

  @Test
  void 취소공고가_아닌_종류는_바뀌지_않고_0을_돌려준다() {
    fixture.insertWithKind(CHANGED, "002", "ACTIVE", "변경공고");
    fixture.insertWithKind(N1, "000", "ACTIVE", "등록공고");
    fixture.insertWithKind(N2, "000", "ACTIVE", "재공고");
    fixture.insertWithKind(RENOTICE, "000", "ACTIVE", "등록공고");
    fixture.insertWithKind(CHANGED, "000", "ACTIVE", null);

    int changed = mapper.markCanceledNotices();

    assertThat(changed).isZero();
    assertThat(statusOf(CHANGED, "002")).isEqualTo("ACTIVE");
    assertThat(statusOf(N1, "000")).isEqualTo("ACTIVE");
    assertThat(statusOf(N2, "000")).isEqualTo("ACTIVE");
    assertThat(statusOf(RENOTICE, "000")).isEqualTo("ACTIVE");
    assertThat(statusOf(CHANGED, "000")).isEqualTo("ACTIVE");
  }

  @Test
  void 같은_공고번호의_앞_차수는_그대로이고_취소공고_차수만_CANCELED가_된다() {
    fixture.insertWithKind(N1, "000", "ACTIVE", "등록공고");
    fixture.insertWithKind(N1, "001", "ACTIVE", "변경공고");
    fixture.insertWithKind(N1, "002", "ACTIVE", CANCEL_KIND);

    mapper.markCanceledNotices();

    assertThat(statusOf(N1, "000")).isEqualTo("ACTIVE");
    assertThat(statusOf(N1, "001")).isEqualTo("ACTIVE");
    assertThat(statusOf(N1, "002")).isEqualTo("CANCELED");
  }

  @Test
  void 두_번_실행하면_두_번째는_0을_돌려주고_상태는_같다() {
    fixture.insertWithKind(N1, "002", "ACTIVE", CANCEL_KIND);
    fixture.insertWithKind(N2, "001", "ACTIVE", CANCEL_KIND);
    mapper.markCanceledNotices();

    int second = mapper.markCanceledNotices();

    assertThat(second).isZero();
    assertThat(statusOf(N1, "002")).isEqualTo("CANCELED");
    assertThat(statusOf(N2, "001")).isEqualTo("CANCELED");
  }

  @Test
  void 이미_CANCELED인_취소공고만_있으면_0을_돌려준다() {
    fixture.insertWithKind(N1, "002", "CANCELED", CANCEL_KIND);

    int changed = mapper.markCanceledNotices();

    assertThat(changed).isZero();
    assertThat(statusOf(N1, "002")).isEqualTo("CANCELED");
  }

  @Test
  void 취소공고_행이_없으면_0을_돌려준다() {
    fixture.insertWithKind(N1, "000", "ACTIVE", "등록공고");

    int changed = mapper.markCanceledNotices();

    assertThat(changed).isZero();
  }
}
