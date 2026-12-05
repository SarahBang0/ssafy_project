package com.ssafy.bidalarm.prespec.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.prespec.domain.CleanedPreSpec;
import com.ssafy.bidalarm.prespec.mapper.PreSpecMapper;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

/** FR-PRESPEC-01.1 상세 조회·번호 정리·404. */
class PreSpecFinderTest {

  private static final String NO = "R26BD00271675";

  PreSpecMapper mapper;
  PreSpecFinder finder;

  @BeforeEach
  void setUp() {
    mapper = mock(PreSpecMapper.class);
    finder = new PreSpecFinder(mapper);
  }

  private CleanedPreSpec row(String no) {
    return new CleanedPreSpec(no, "사업명", null, null, null, null, null, null, null, null, "{}");
  }

  private ErrorCode errorOf(String input) {
    BusinessException e = catchThrowableOfType(BusinessException.class, () -> finder.find(input));
    assertThat(e).isNotNull();
    return e.getErrorCode();
  }

  @Test
  void 앞뒤_일반_공백은_지우고_매퍼에_넘긴다() {
    CleanedPreSpec row = row(NO);
    given(mapper.findByNo(NO)).willReturn(Optional.of(row));

    CleanedPreSpec result = finder.find(" " + NO + " ");

    assertThat(result).isSameAs(row);
    verify(mapper).findByNo(NO);
  }

  @Test
  void 앞뒤_전각_공백_U3000도_Java_strip으로_지우고_매퍼에_넘긴다() {
    CleanedPreSpec row = row(NO);
    given(mapper.findByNo(NO)).willReturn(Optional.of(row));

    CleanedPreSpec result = finder.find("　" + NO + "　");

    assertThat(result).isSameAs(row);
    verify(mapper).findByNo(NO);
  }

  @Test
  void 소문자_입력은_대문자로_바꿔_매퍼에_넘기고_결과는_매퍼가_준_값_그대로다() {
    given(mapper.findByNo(NO)).willReturn(Optional.of(row(NO)));

    CleanedPreSpec result = finder.find("r26bd00271675");

    verify(mapper).findByNo(NO);
    assertThat(result.preSpecNo()).isEqualTo(NO);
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
    String twenty = "R26BD002716750000000";
    assertThat(twenty).hasSize(20);
    given(mapper.findByNo(twenty)).willReturn(Optional.of(row(twenty)));

    finder.find(twenty);

    verify(mapper).findByNo(twenty);
  }

  @Test
  void 정리_후_21자는_INVALID_INPUT이고_매퍼를_부르지_않는다() {
    String twentyOne = "R26BD0027167500000000";
    assertThat(twentyOne).hasSize(21);

    assertThat(errorOf(twentyOne)).isEqualTo(ErrorCode.INVALID_INPUT);
    verifyNoInteractions(mapper);
  }

  @Test
  void 앞뒤_공백_포함_22자라도_정리하면_20자면_정리한_값으로_매퍼를_부른다() {
    String twenty = "R26BD002716750000000";
    String padded = " " + twenty + " ";
    assertThat(padded).hasSize(22);
    given(mapper.findByNo(twenty)).willReturn(Optional.of(row(twenty)));

    finder.find(padded);

    verify(mapper).findByNo(twenty);
  }

  @Test
  void 매퍼가_empty를_주면_PRE_SPEC_NOT_FOUND이고_상태코드는_404다() {
    given(mapper.findByNo(anyString())).willReturn(Optional.empty());

    assertThat(errorOf("R26BD00000000")).isEqualTo(ErrorCode.PRE_SPEC_NOT_FOUND);
    assertThat(ErrorCode.PRE_SPEC_NOT_FOUND.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
  }
}
