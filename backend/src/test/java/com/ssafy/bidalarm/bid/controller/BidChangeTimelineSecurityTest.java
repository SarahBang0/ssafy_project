package com.ssafy.bidalarm.bid.controller;

import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.bid.dto.BidChangeTimelineResponse;
import com.ssafy.bidalarm.bid.service.BidChangeNoteReadService;
import com.ssafy.bidalarm.bid.service.BidChangeTimelineService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** FR-BID-05.3 GET /api/bids/{bidNo}/changes 로그인 없이 열림 (보안). */
@SpringBootTest
@AutoConfigureMockMvc
class BidChangeTimelineSecurityTest {

  private static final String NO = "R26BK01736987";

  @Autowired MockMvc mockMvc;

  @MockitoBean BidChangeTimelineService timelineService;
  @MockitoBean BidChangeNoteReadService noteReadService;

  // 케이스 5
  @Test
  void 헤더_없이_변경_타임라인을_부르면_200이다() throws Exception {
    given(timelineService.getTimeline(NO))
        .willReturn(new BidChangeTimelineResponse(NO, List.of(), null));

    mockMvc.perform(get("/api/bids/" + NO + "/changes")).andExpect(status().isOk());
  }
}
