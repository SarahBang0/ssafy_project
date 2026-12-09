package com.ssafy.bidalarm.bid.controller;

import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.bid.domain.BidChange;
import com.ssafy.bidalarm.bid.domain.BidChangeType;
import com.ssafy.bidalarm.bid.dto.BidChangeNoteView;
import com.ssafy.bidalarm.bid.dto.BidChangeTimelineResponse;
import com.ssafy.bidalarm.bid.service.BidChangeNoteReadService;
import com.ssafy.bidalarm.bid.service.BidChangeTimelineService;
import com.ssafy.bidalarm.global.config.JacksonConfig;
import com.ssafy.bidalarm.global.exception.GlobalExceptionHandler;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** FR-AI-06.5 GET /api/bids/{bidNo}/changes 의 steps[].explanation. */
@WebMvcTest(BidChangeTimelineController.class)
@Import({GlobalExceptionHandler.class, JacksonConfig.class})
class BidChangeTimelineNoteControllerTest {

  private static final String NO = "R26BK01736987";
  private static final String URL = "/api/bids/" + NO + "/changes";

  @Autowired MockMvc mockMvc;

  @MockitoBean BidChangeTimelineService timelineService;
  @MockitoBean BidChangeNoteReadService noteReadService;

  private void givenThreeSteps() {
    BidChange change =
        new BidChange(
            BidChangeType.CLOSE_AT, "2026-10-20T10:00:00+09:00", "2026-10-27T10:00:00+09:00");
    LocalDateTime at = LocalDateTime.of(2026, 10, 16, 9, 30);
    given(timelineService.getTimeline(NO))
        .willReturn(
            new BidChangeTimelineResponse(
                NO,
                List.of(
                    new BidChangeTimelineResponse.Step("001", "000", at, List.of(change)),
                    new BidChangeTimelineResponse.Step("002", "001", at, List.of(change)),
                    new BidChangeTimelineResponse.Step("003", "002", at, List.of())),
                LocalDateTime.of(2026, 12, 3, 10, 0)));
  }

  // 케이스 4
  @Test
  void 해설이_있는_차수만_explanation에_글과_시각이_있고_나머지는_null이다() throws Exception {
    givenThreeSteps();
    given(noteReadService.findByBidNo(NO))
        .willReturn(
            Map.of("001", new BidChangeNoteView("마감이 늦춰졌어요.", "2026-12-09T12:00:00+09:00")));

    mockMvc
        .perform(get(URL))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.steps[0].explanation.text").value("마감이 늦춰졌어요."))
        .andExpect(
            jsonPath("$.data.steps[0].explanation.madeAt").value("2026-12-09T12:00:00+09:00"))
        .andExpect(jsonPath("$.data.steps[1]").value(hasKey("explanation")))
        .andExpect(jsonPath("$.data.steps[1].explanation").value(nullValue()))
        .andExpect(jsonPath("$.data.steps[2]").value(hasKey("explanation")))
        .andExpect(jsonPath("$.data.steps[2].explanation").value(nullValue()))
        .andExpect(jsonPath("$.data.steps[0].bidNoticeOrd").value("001"))
        .andExpect(jsonPath("$.data.steps[0].changes[0].type").value("CLOSE_AT"))
        .andExpect(jsonPath("$.data.steps[2].changes").isEmpty())
        .andExpect(jsonPath("$.data.collectedAt").value("2026-12-03T10:00:00+09:00"));
  }

  // 케이스 5
  @Test
  void 해설_읽기가_빈_결과면_모든_explanation이_null이고_나머지는_정상이다() throws Exception {
    givenThreeSteps();
    given(noteReadService.findByBidNo(NO)).willReturn(Map.of());

    mockMvc
        .perform(get(URL))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.steps[0]").value(hasKey("explanation")))
        .andExpect(jsonPath("$.data.steps[0].explanation").value(nullValue()))
        .andExpect(jsonPath("$.data.steps[1].explanation").value(nullValue()))
        .andExpect(jsonPath("$.data.steps[2].explanation").value(nullValue()))
        .andExpect(jsonPath("$.data.steps[1].bidNoticeOrd").value("002"))
        .andExpect(jsonPath("$.data.collectedAt").value("2026-12-03T10:00:00+09:00"));
  }
}
