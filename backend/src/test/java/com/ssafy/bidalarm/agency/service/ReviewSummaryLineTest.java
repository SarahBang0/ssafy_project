package com.ssafy.bidalarm.agency.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** FR-REVIEW-06.1 summaryLine 만들기 (정한 것 7번). 길이는 코드포인트로 센다. */
class ReviewSummaryLineTest {

  private static final String EMOJI = new String(Character.toChars(0x1F600));

  @Test
  void 글이_61자면_앞_60자만_남기고_말줄임표를_붙인다() {
    String content = "가".repeat(61);

    String line = ReviewSummaryLine.of(content);

    assertThat(line).isEqualTo("가".repeat(60) + "…");
  }

  @Test
  void 글이_60자면_그대로_둔다() {
    String content = "가".repeat(60);

    String line = ReviewSummaryLine.of(content);

    assertThat(line).isEqualTo("가".repeat(60));
  }

  @Test
  void 줄바꿈_탭_이어진_공백은_공백_하나로_줄이고_앞뒤_공백은_뺀다() {
    String content = "  가\n나\t\t다   라 \r\n마  ";

    String line = ReviewSummaryLine.of(content);

    assertThat(line).isEqualTo("가 나 다 라 마");
  }

  @Test
  void 정리_전에는_61자_이상이어도_정리_뒤_60자_이하면_말줄임표가_없다() {
    String content = "가".repeat(30) + " ".repeat(35) + "나".repeat(29);

    String line = ReviewSummaryLine.of(content);

    assertThat(line).isEqualTo("가".repeat(30) + " " + "나".repeat(29));
  }

  @Test
  void 앞_60자의_끝이_공백이면_그_공백을_빼고_말줄임표를_붙인다() {
    String content = "가".repeat(59) + " " + "나".repeat(5);

    String line = ReviewSummaryLine.of(content);

    assertThat(line).isEqualTo("가".repeat(59) + "…");
  }

  @Test
  void 이모지_61개면_이모지가_깨지지_않게_60개만_남기고_말줄임표를_붙인다() {
    String content = EMOJI.repeat(61);

    String line = ReviewSummaryLine.of(content);

    assertThat(line).isEqualTo(EMOJI.repeat(60) + "…");
  }
}
