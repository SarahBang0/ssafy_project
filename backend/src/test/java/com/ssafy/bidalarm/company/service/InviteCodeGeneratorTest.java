package com.ssafy.bidalarm.company.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** FR-USER-07.2 케이스 3: 실제 생성기는 0·O·1·I를 뺀 대문자+숫자 8자만 낸다. */
class InviteCodeGeneratorTest {

  @Test
  void 실제_생성기로_200번_뽑으면_모두_8자이고_정해진_글자만_쓴다() {
    // Given
    InviteCodeGenerator generator = new InviteCodeGenerator();

    // When / Then
    for (int i = 0; i < 200; i++) {
      assertThat(generator.next()).matches("[A-HJ-NP-Z2-9]{8}");
    }
  }
}
