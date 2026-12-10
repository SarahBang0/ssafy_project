package com.ssafy.bidalarm.bid.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.service.BidSearchCondition;
import com.ssafy.bidalarm.bid.service.BidSearchReader;
import com.ssafy.bidalarm.bid.service.BidSearchResult;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;

/** BUG-1354 검색 agencyCode: 수요기관 코드 정확히 일치. 이름 포함(agency)과 둘 다 오면 AND. */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class BidSearchReaderAgencyCodeTest {

  private static final Clock CLOCK =
      Clock.fixed(Instant.parse("2026-12-03T01:00:00Z"), ZoneOffset.UTC);

  private static final String A = "R26BK00000001";
  private static final String B = "R26BK00000002";

  @Autowired BidSearchMapper mapper;
  @Autowired DataSource dataSource;

  @BeforeEach
  void setUp() {
    JdbcTemplate jdbc = new JdbcTemplate(dataSource);
    jdbc.update("DELETE FROM bid_notice");
    jdbc.update("DELETE FROM bid");
    BidNoticeFixture fixture = new BidNoticeFixture(dataSource);
    fixture.insertText(A, "000", "공고 가", "충청남도 예산군", null);
    fixture.insertText(B, "000", "공고 나", "충청남도 예산군 농업기술센터", null);
    jdbc.update("UPDATE bid_notice SET demand_agency_code = 'A1' WHERE bid_no = ?", A);
    jdbc.update("UPDATE bid_notice SET demand_agency_code = 'B2' WHERE bid_no = ?", B);
  }

  private List<String> read(String agency, String agencyCode) {
    BidSearchCondition c = new BidSearchCondition();
    c.setAgency(agency);
    c.setAgencyCode(agencyCode);
    BidSearchResult result = new BidSearchReader(CLOCK, mapper).read(c);
    return result.items().stream().map(BidNotice::getBidNo).toList();
  }

  @Test
  void 수요기관_코드가_같은_공고만_나온다() {
    assertThat(read(null, "A1")).containsExactly(A);
  }

  @Test
  void 수요기관명만_주면_이름이_포함된_두_기관_공고가_모두_나온다() {
    assertThat(read("충청남도 예산군", null)).containsExactlyInAnyOrder(A, B);
  }

  @Test
  void 코드의_대소문자가_다르면_안_걸린다() {
    assertThat(read(null, "a1")).isEmpty();
  }

  @Test
  void 코드가_공백뿐이면_조건으로_안_쓴다() {
    assertThat(read(null, " ")).containsExactlyInAnyOrder(A, B);
  }
}
