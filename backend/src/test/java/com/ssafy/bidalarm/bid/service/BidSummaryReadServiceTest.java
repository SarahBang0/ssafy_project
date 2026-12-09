package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.domain.BidSummaryRow;
import com.ssafy.bidalarm.bid.dto.BidSummaryResponse;
import com.ssafy.bidalarm.bid.mapper.BidSummaryMapper;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.util.ReflectionTestUtils;

/** FR-AI-02.5 요약 조회 서비스. */
@ExtendWith({MockitoExtension.class, OutputCaptureExtension.class})
@MockitoSettings(strictness = Strictness.LENIENT)
class BidSummaryReadServiceTest {

  static final String NO = "R26BK01736987";
  static final String THREE = "[\"첫째 줄\",\"둘째 줄\",\"셋째 줄\"]";
  static final LocalDateTime MADE = LocalDateTime.of(2026, 12, 8, 12, 0);

  @Mock BidNoticeFinder finder;
  @Mock BidSummaryMapper mapper;

  @InjectMocks BidSummaryReadService service;

  private void givenLatest(String ord) {
    BidNotice n = new BidNotice();
    ReflectionTestUtils.setField(n, "bidNo", NO);
    ReflectionTestUtils.setField(n, "bidOrd", ord);
    given(finder.find(NO)).willReturn(n);
  }

  private void givenRow(String ord, String json) {
    given(mapper.find(NO, ord)).willReturn(Optional.of(new BidSummaryRow(NO, ord, json, MADE)));
  }

  // 케이스 1
  @Test
  void 최신_차수에_요약이_있으면_줄과_만든_시각에_오프셋을_붙여_돌려준다() {
    givenLatest("001");
    givenRow("001", THREE);

    BidSummaryResponse res = service.get(NO);

    assertThat(res.bidNoticeNo()).isEqualTo(NO);
    assertThat(res.bidNoticeOrd()).isEqualTo("001");
    assertThat(res.summary().lines()).containsExactly("첫째 줄", "둘째 줄", "셋째 줄");
    assertThat(res.summary().madeAt()).isEqualTo("2026-12-08T12:00:00+09:00");
  }

  // 케이스 2
  @Test
  void 앞_차수에만_요약이_있으면_최신_차수의_summary는_null이다() {
    givenLatest("001");
    givenRow("000", THREE);
    given(mapper.find(NO, "001")).willReturn(Optional.empty());

    BidSummaryResponse res = service.get(NO);

    assertThat(res.bidNoticeOrd()).isEqualTo("001");
    assertThat(res.summary()).isNull();
  }

  // 케이스 3 (1)
  @Test
  void lines_json이_JSON이_아니면_summary는_null이고_WARN_한_줄이다(CapturedOutput output) {
    givenLatest("001");
    givenRow("001", "이건 JSON이 아님");

    BidSummaryResponse res = service.get(NO);

    assertThat(res.summary()).isNull();
    assertThat(warnCount(output)).isEqualTo(1);
  }

  // 케이스 3 (2)
  @Test
  void lines_json이_2줄이면_summary는_null이고_WARN_한_줄이다(CapturedOutput output) {
    givenLatest("001");
    givenRow("001", "[\"첫째 줄\",\"둘째 줄\"]");

    BidSummaryResponse res = service.get(NO);

    assertThat(res.summary()).isNull();
    assertThat(warnCount(output)).isEqualTo(1);
  }

  // 케이스 4
  @Test
  void 요약_읽기에서_DB_오류가_나도_예외_없이_summary는_null이다() {
    givenLatest("001");
    given(mapper.find(any(), any())).willThrow(new RuntimeException("DB 오류"));

    BidSummaryResponse res = service.get(NO);

    assertThat(res.bidNoticeNo()).isEqualTo(NO);
    assertThat(res.summary()).isNull();
  }

  private static long warnCount(CapturedOutput output) {
    return output.getOut().lines().filter(l -> l.contains("WARN")).count();
  }
}
