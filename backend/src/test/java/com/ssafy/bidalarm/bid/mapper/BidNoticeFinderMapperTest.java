package com.ssafy.bidalarm.bid.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.domain.BidStatus;
import com.ssafy.bidalarm.bid.service.BidNoticeFinder;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-BID-03.1 상세 조회·입력 정리·404. */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class BidNoticeFinderMapperTest {

  @Autowired BidNoticeMapper mapper;
  @Autowired DataSource dataSource;

  BidNoticeFixture fixture;
  BidNoticeFinder finder;

  @BeforeEach
  void setUp() {
    JdbcTemplate jdbc = new JdbcTemplate(dataSource);
    jdbc.update("DELETE FROM bid_notice");
    jdbc.update("DELETE FROM bid");
    fixture = new BidNoticeFixture(dataSource);
    finder = new BidNoticeFinder(mapper);
  }

  @Test
  void 차수가_여럿이면_최신_차수_행을_돌려준다() {
    fixture.insert("R26BK01736987", "000", "ACTIVE");
    fixture.insert("R26BK01736987", "001", "ACTIVE");

    BidNotice result = finder.find("R26BK01736987");

    assertThat(result.getBidOrd()).isEqualTo("001");
  }

  @Test
  void 차수가_하나뿐이면_그_행을_돌려준다() {
    fixture.insert("R26BK01773383", "000", "ACTIVE");

    BidNotice result = finder.find("R26BK01773383");

    assertThat(result.getBidOrd()).isEqualTo("000");
  }

  @Test
  void 공고가_없으면_BID_NOT_FOUND다() {
    BusinessException e =
        catchThrowableOfType(BusinessException.class, () -> finder.find("R26BK00000000"));

    assertThat(e).isNotNull();
    assertThat(e.getErrorCode()).isEqualTo(ErrorCode.BID_NOT_FOUND);
  }

  @Test
  void 최신_차수가_취소여도_예외_없이_그_행과_CANCELED를_돌려준다() {
    fixture.insertTimed("R26BK01766517", "000", "ACTIVE", null, "2026-10-23 18:00:00");
    fixture.insertTimed("R26BK01766517", "001", "ACTIVE", null, "2026-10-23 18:00:00");
    fixture.insertTimed("R26BK01766517", "002", "CANCELED", null, "2026-10-23 18:00:00");

    BidNotice result = finder.find("R26BK01766517");

    assertThat(result.getBidOrd()).isEqualTo("002");
    assertThat(result.getStatus()).isEqualTo(BidStatus.CANCELED);
  }

  @Test
  void 소문자로_입력해도_대문자로_바꿔_DB의_공고를_찾는다() {
    // H2는 문자열 비교가 대소문자를 구분하므로, 찾았다면 대문자 변환이 된 것이다
    fixture.insert("R26BK01773383", "000", "ACTIVE");

    BidNotice result = finder.find("r26bk01773383");

    assertThat(result.getBidNo()).isEqualTo("R26BK01773383");
  }
}
