package com.ssafy.bidalarm.bid.controller;

import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.bid.domain.BidChange;
import com.ssafy.bidalarm.bid.domain.BidChangeType;
import com.ssafy.bidalarm.bid.dto.BidChangeTimelineResponse;
import com.ssafy.bidalarm.bid.service.BidChangeNoteReadService;
import com.ssafy.bidalarm.bid.service.BidChangeTimelineService;
import com.ssafy.bidalarm.global.config.JacksonConfig;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.global.exception.GlobalExceptionHandler;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** FR-BID-05.3 GET /api/bids/{bidNo}/changes. */
@WebMvcTest(BidChangeTimelineController.class)
@Import({GlobalExceptionHandler.class, JacksonConfig.class})
class BidChangeTimelineControllerTest {

  private static final String NO = "R26BK01736987";
  private static final String URL = "/api/bids/" + NO + "/changes";

  @Autowired MockMvc mockMvc;

  @MockitoBean BidChangeTimelineService timelineService;
  @MockitoBean BidChangeNoteReadService noteReadService;

  // 케이스 1
  @Test
  void 인증_없이_호출하면_200이고_차수_묶음과_변경_항목이_그대로_나간다() throws Exception {
    BidChangeTimelineResponse.Step step =
        new BidChangeTimelineResponse.Step(
            "001",
            "000",
            LocalDateTime.of(2026, 10, 16, 9, 30),
            List.of(
                new BidChange(
                    BidChangeType.CLOSE_AT,
                    "2026-10-20T10:00:00+09:00",
                    "2026-10-27T10:00:00+09:00"),
                new BidChange(BidChangeType.ATTACHMENT_REMOVED, "공고서.hwp", null)));
    given(timelineService.getTimeline(NO))
        .willReturn(
            new BidChangeTimelineResponse(NO, List.of(step), LocalDateTime.of(2026, 12, 3, 10, 0)));

    mockMvc
        .perform(get(URL))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.error").value(nullValue()))
        .andExpect(jsonPath("$.data.bidNoticeNo").value(NO))
        .andExpect(jsonPath("$.data.steps[0].bidNoticeOrd").value("001"))
        .andExpect(jsonPath("$.data.steps[0].prevBidOrd").value("000"))
        .andExpect(jsonPath("$.data.steps[0].changedAt").value("2026-10-16T09:30:00+09:00"))
        .andExpect(jsonPath("$.data.steps[0].changes[0].type").value("CLOSE_AT"))
        .andExpect(
            jsonPath("$.data.steps[0].changes[0].oldValue").value("2026-10-20T10:00:00+09:00"))
        .andExpect(
            jsonPath("$.data.steps[0].changes[0].newValue").value("2026-10-27T10:00:00+09:00"))
        .andExpect(jsonPath("$.data.steps[0].changes[1].type").value("ATTACHMENT_REMOVED"))
        .andExpect(jsonPath("$.data.steps[0].changes[1].oldValue").value("공고서.hwp"))
        .andExpect(jsonPath("$.data.steps[0].changes[1].newValue").value(nullValue()))
        .andExpect(jsonPath("$.data.collectedAt").value("2026-12-03T10:00:00+09:00"));
  }

  // 케이스 2
  @Test
  void changedAt과_collectedAt과_newValue가_null이어도_키는_남는다() throws Exception {
    BidChangeTimelineResponse.Step step =
        new BidChangeTimelineResponse.Step(
            "001",
            "000",
            null,
            List.of(new BidChange(BidChangeType.ATTACHMENT_REMOVED, "공고서.hwp", null)));
    given(timelineService.getTimeline(NO))
        .willReturn(new BidChangeTimelineResponse(NO, List.of(step), null));

    mockMvc
        .perform(get(URL))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.steps[0]").value(hasKey("changedAt")))
        .andExpect(jsonPath("$.data.steps[0].changedAt").value(nullValue()))
        .andExpect(jsonPath("$.data").value(hasKey("collectedAt")))
        .andExpect(jsonPath("$.data.collectedAt").value(nullValue()))
        .andExpect(jsonPath("$.data.steps[0].changes[0]").value(hasKey("newValue")))
        .andExpect(jsonPath("$.data.steps[0].changes[0].newValue").value(nullValue()));
  }

  // 케이스 3
  @Test
  void steps가_비어_있으면_빈_배열로_나간다() throws Exception {
    given(timelineService.getTimeline(NO))
        .willReturn(new BidChangeTimelineResponse(NO, List.of(), null));

    mockMvc
        .perform(get(URL))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.steps").isArray())
        .andExpect(jsonPath("$.data.steps", hasSize(0)));
  }

  // 케이스 4
  @Test
  void 공고가_없으면_404_BID_NOT_FOUND이다() throws Exception {
    given(timelineService.getTimeline(NO))
        .willThrow(new BusinessException(ErrorCode.BID_NOT_FOUND));

    mockMvc
        .perform(get(URL))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.data").value(nullValue()))
        .andExpect(jsonPath("$.error.code").value("BID_NOT_FOUND"));
  }

  // 케이스 4
  @Test
  void 공고번호가_잘못되면_400_INVALID_INPUT이다() throws Exception {
    given(timelineService.getTimeline(NO))
        .willThrow(new BusinessException(ErrorCode.INVALID_INPUT));

    mockMvc
        .perform(get(URL))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }
}
