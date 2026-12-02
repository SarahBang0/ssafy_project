package com.ssafy.bidalarm.global.exception;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

/** FR-USER-04.5 FORBIDDEN 에러 코드. */
class ErrorCodeForbiddenTest {

  // 8
  @Test
  void FORBIDDEN_상태는_403이다() {
    // Given / When / Then
    assertThat(ErrorCode.FORBIDDEN.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
  }

  // 8
  @Test
  void FORBIDDEN_기본_문구는_권한이_없어요다() {
    // Given / When / Then
    assertThat(ErrorCode.FORBIDDEN.getDefaultMessage()).isEqualTo("권한이 없어요");
  }
}
