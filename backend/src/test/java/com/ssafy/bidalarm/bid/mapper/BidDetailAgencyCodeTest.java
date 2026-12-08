package com.ssafy.bidalarm.bid.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.ssafy.bidalarm.bid.dto.BidDetail;
import com.ssafy.bidalarm.bid.service.BidAttachmentReader;
import com.ssafy.bidalarm.bid.service.BidDetailService;
import com.ssafy.bidalarm.bid.service.BidNoticeFinder;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-REVIEW-01.6 공고 상세의 수요기관 코드 (DB 값에서 그대로). */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class BidDetailAgencyCodeTest {

  @Autowired BidNoticeMapper mapper;
  @Autowired DataSource dataSource;

  JdbcTemplate jdbc;
  BidNoticeFixture fixture;
  BidDetailService service;

  @BeforeEach
  void setUp() {
    jdbc = new JdbcTemplate(dataSource);
    jdbc.update("DELETE FROM bid_notice");
    jdbc.update("DELETE FROM bid");
    fixture = new BidNoticeFixture(dataSource);
    service =
        new BidDetailService(
            new BidNoticeFinder(mapper),
            mock(BidAttachmentReader.class),
            mock(com.ssafy.bidalarm.bid.mapper.CollectLogMapper.class),
            mock(PreSpecLeadMapper.class));
  }

  private void insertWithCode(String bidNo, String bidOrd, String code) {
    fixture.insert(bidNo, bidOrd, "ACTIVE");
    jdbc.update(
        "UPDATE bid_notice SET demand_agency_code = ? WHERE bid_no = ? AND bid_ord = ?",
        code,
        bidNo,
        bidOrd);
  }

  @Test
  void 최신_차수의_수요기관_코드가_그대로_내려온다() {
    insertWithCode("R26BK01736987", "000", "1230000");

    BidDetail res = service.getDetail("R26BK01736987");

    assertThat(res.demandAgencyCode()).isEqualTo("1230000");
  }

  @Test
  void 차수마다_코드가_다르면_최신_차수의_코드가_내려온다() {
    insertWithCode("R26BK01736987", "000", "A1");
    insertWithCode("R26BK01736987", "001", "B1");

    BidDetail res = service.getDetail("R26BK01736987");

    assertThat(res.demandAgencyCode()).isEqualTo("B1");
  }

  @Test
  void 최신_차수의_코드가_NULL이면_null이고_코드가_있는_공고는_값이_있다() {
    insertWithCode("R26BK00000001", "000", null);
    insertWithCode("R26BK00000002", "000", "1230000");

    BidDetail withNull = service.getDetail("R26BK00000001");
    BidDetail withCode = service.getDetail("R26BK00000002");

    assertThat(withNull.demandAgencyCode()).isNull();
    assertThat(withCode.demandAgencyCode()).isEqualTo("1230000");
  }

  @Test
  void 최신_차수의_코드가_빈_문자열이면_null이고_코드가_있는_공고는_값이_있다() {
    insertWithCode("R26BK00000003", "000", "");
    insertWithCode("R26BK00000004", "000", "1230000");

    BidDetail withEmpty = service.getDetail("R26BK00000003");
    BidDetail withCode = service.getDetail("R26BK00000004");

    assertThat(withEmpty.demandAgencyCode()).isNull();
    assertThat(withCode.demandAgencyCode()).isEqualTo("1230000");
  }
}
