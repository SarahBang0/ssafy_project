package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

import com.ssafy.bidalarm.bid.domain.BidChangeNoteRow;
import com.ssafy.bidalarm.bid.dto.BidChangeNoteView;
import com.ssafy.bidalarm.bid.mapper.BidChangeNoteMapper;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

/** FR-AI-06.5 변경 해설 조회 서비스. */
@ExtendWith({MockitoExtension.class, OutputCaptureExtension.class})
@MockitoSettings(strictness = Strictness.LENIENT)
class BidChangeNoteReadServiceTest {

  static final String NO = "R26BK01736987";
  static final LocalDateTime MADE = LocalDateTime.of(2026, 12, 9, 12, 0);

  @Mock BidChangeNoteMapper mapper;

  @InjectMocks BidChangeNoteReadService service;

  // 케이스 1
  @Test
  void 차수에_해설이_저장돼_있으면_글과_만든_시각에_오프셋을_붙여_돌려준다() {
    given(mapper.findByBidNo(NO))
        .willReturn(List.of(new BidChangeNoteRow(NO, "001", "마감이 일주일 늦춰졌어요.", MADE)));

    Map<String, BidChangeNoteView> res = service.findByBidNo(NO);

    assertThat(res.get("001"))
        .isEqualTo(new BidChangeNoteView("마감이 일주일 늦춰졌어요.", "2026-12-09T12:00:00+09:00"));
  }

  // 케이스 2
  @Test
  void 저장된_글이_공백뿐이면_그_차수는_없다() {
    given(mapper.findByBidNo(NO)).willReturn(List.of(new BidChangeNoteRow(NO, "001", "   ", MADE)));

    Map<String, BidChangeNoteView> res = service.findByBidNo(NO);

    assertThat(res.get("001")).isNull();
  }

  // 케이스 3
  @Test
  void 해설_읽기에서_DB_오류가_나도_빈_결과이고_WARN_한_줄이다(CapturedOutput output) {
    given(mapper.findByBidNo(NO)).willThrow(new RuntimeException("DB 오류"));

    Map<String, BidChangeNoteView> res = service.findByBidNo(NO);

    assertThat(res).isEmpty();
    assertThat(output.getOut().lines().filter(l -> l.contains("WARN")).count()).isEqualTo(1);
  }
}
