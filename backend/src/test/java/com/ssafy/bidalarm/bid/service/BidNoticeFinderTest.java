package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.mapper.BidNoticeMapper;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

/** FR-BID-03.1 상세 조회·입력 정리·404. */
class BidNoticeFinderTest {

  private static final String NO = "R26BK01773383";

  BidNoticeMapper mapper;
  BidNoticeFinder finder;

  @BeforeEach
  void setUp() {
    mapper = mock(BidNoticeMapper.class);
    finder = new BidNoticeFinder(mapper);
  }

  private BidNotice notice(String no) {
    BidNotice n = new BidNotice();
    ReflectionTestUtils.setField(n, "bidNo", no);
    ReflectionTestUtils.setField(n, "bidOrd", "000");
    return n;
  }

  private ErrorCode errorOf(String input) {
    BusinessException e = catchThrowableOfType(BusinessException.class, () -> finder.find(input));
    assertThat(e).isNotNull();
    return e.getErrorCode();
  }

  @Test
  void 앞뒤_일반_공백은_지우고_매퍼에_넘긴다() {
    BidNotice row = notice(NO);
    given(mapper.findLatestByBidNo(NO)).willReturn(Optional.of(row));

    BidNotice result = finder.find(" " + NO + " ");

    assertThat(result).isSameAs(row);
    verify(mapper).findLatestByBidNo(NO);
  }

  @Test
  void 앞뒤_전각_공백_U3000도_Java_strip으로_지우고_매퍼에_넘긴다() {
    // 전각 공백(U+3000)은 trim()으로는 안 지워지고 Java strip()으로만 지워진다
    BidNotice row = notice(NO);
    given(mapper.findLatestByBidNo(NO)).willReturn(Optional.of(row));

    BidNotice result = finder.find("　" + NO + "　");

    assertThat(result).isSameAs(row);
    verify(mapper).findLatestByBidNo(NO);
  }

  @Test
  void 소문자_입력은_대문자로_바꿔_매퍼에_넘기고_결과는_매퍼가_준_값_그대로다() {
    BidNotice row = notice(NO);
    given(mapper.findLatestByBidNo(NO)).willReturn(Optional.of(row));

    BidNotice result = finder.find("r26bk01773383");

    verify(mapper).findLatestByBidNo(NO);
    assertThat(result.getBidNo()).isEqualTo(NO);
  }

  @Test
  void null이면_INVALID_INPUT이고_매퍼를_부르지_않는다() {
    assertThat(errorOf(null)).isEqualTo(ErrorCode.INVALID_INPUT);
    verifyNoInteractions(mapper);
  }

  @Test
  void 빈_문자열이면_INVALID_INPUT이고_매퍼를_부르지_않는다() {
    assertThat(errorOf("")).isEqualTo(ErrorCode.INVALID_INPUT);
    verifyNoInteractions(mapper);
  }

  @Test
  void 공백만_있으면_INVALID_INPUT이고_매퍼를_부르지_않는다() {
    assertThat(errorOf("   ")).isEqualTo(ErrorCode.INVALID_INPUT);
    verifyNoInteractions(mapper);
  }

  @Test
  void 정리_후_20자는_그대로_매퍼에_넘긴다() {
    String twenty = "A".repeat(20);
    given(mapper.findLatestByBidNo(twenty)).willReturn(Optional.of(notice(twenty)));

    finder.find(twenty);

    verify(mapper).findLatestByBidNo(twenty);
  }

  @Test
  void 정리_후_21자는_INVALID_INPUT이고_매퍼를_부르지_않는다() {
    assertThat(errorOf("A".repeat(21))).isEqualTo(ErrorCode.INVALID_INPUT);
    verifyNoInteractions(mapper);
  }

  @Test
  void 앞뒤_공백_포함_22자라도_정리하면_20자면_정리한_값으로_매퍼를_부른다() {
    String twenty = "A".repeat(20);
    given(mapper.findLatestByBidNo(twenty)).willReturn(Optional.of(notice(twenty)));

    finder.find(" " + twenty + " ");

    verify(mapper).findLatestByBidNo(twenty);
  }

  @Test
  void 매퍼가_empty를_주면_BID_NOT_FOUND이고_상태코드는_404다() {
    given(mapper.findLatestByBidNo(anyString())).willReturn(Optional.empty());

    assertThat(errorOf("R26BK00000000")).isEqualTo(ErrorCode.BID_NOT_FOUND);
    assertThat(ErrorCode.BID_NOT_FOUND.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
  }
}
