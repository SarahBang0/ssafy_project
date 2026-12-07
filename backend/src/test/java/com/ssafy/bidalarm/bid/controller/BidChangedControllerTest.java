package com.ssafy.bidalarm.bid.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.bid.dto.ChangedBidsResponse;
import com.ssafy.bidalarm.bid.service.BidChangedService;
import com.ssafy.bidalarm.global.config.JacksonConfig;
import com.ssafy.bidalarm.global.exception.GlobalExceptionHandler;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** FR-BID-05.4 GET /api/bids/changed. */
@WebMvcTest(BidChangedController.class)
@Import({GlobalExceptionHandler.class, JacksonConfig.class})
class BidChangedControllerTest {

  @Autowired MockMvc mockMvc;

  @MockitoBean BidChangedService changedService;

  // 케이스 6
  @Test
  void 토큰_없이_부르면_200이고_changedBidNos_배열이_나간다() throws Exception {
    given(changedService.find("A,B")).willReturn(new ChangedBidsResponse(List.of("A")));

    mockMvc
        .perform(get("/api/bids/changed").param("bidNos", "A,B"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.error").value(nullValue()))
        .andExpect(jsonPath("$.data.changedBidNos", hasSize(1)))
        .andExpect(jsonPath("$.data.changedBidNos[0]").value("A"));
  }
}
