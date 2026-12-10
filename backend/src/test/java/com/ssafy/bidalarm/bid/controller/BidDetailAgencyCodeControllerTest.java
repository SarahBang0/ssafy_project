package com.ssafy.bidalarm.bid.controller;

import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.dto.BidDetail;
import com.ssafy.bidalarm.bid.service.BidDetailService;
import com.ssafy.bidalarm.global.config.JacksonConfig;
import com.ssafy.bidalarm.global.exception.GlobalExceptionHandler;
import com.ssafy.bidalarm.watch.mapper.WatchMapper;
import com.ssafy.bidalarm.watch.service.WatchedBidMarker;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

/** FR-REVIEW-01.6 응답 JSON에 demandAgencyCode 키. */
@WebMvcTest(BidDetailController.class)
@Import({GlobalExceptionHandler.class, JacksonConfig.class, WatchedBidMarker.class})
class BidDetailAgencyCodeControllerTest {

  private static final String NO = "R26BK01736987";

  @Autowired MockMvc mockMvc;

  @MockitoBean BidDetailService bidDetailService;
  @MockitoBean WatchMapper watchMapper;

  private BidDetail 상세(String code) {
    BidNotice n = new BidNotice();
    ReflectionTestUtils.setField(n, "bidNo", NO);
    ReflectionTestUtils.setField(n, "bidOrd", "000");
    ReflectionTestUtils.setField(n, "title", "도로 보수 공사");
    ReflectionTestUtils.setField(n, "demandAgencyCode", code);
    return BidDetail.from(n, List.of(), LocalDateTime.of(2026, 12, 5, 10, 0));
  }

  @Test
  void 코드가_있으면_응답에_demandAgencyCode가_그_값으로_내려온다() throws Exception {
    given(bidDetailService.getDetail(anyString())).willReturn(상세("1230000"));

    mockMvc
        .perform(get("/api/bids/" + NO))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.demandAgencyCode").value("1230000"));
  }

  @Test
  void 코드가_없어도_응답에_demandAgencyCode_키가_있고_값은_null이다() throws Exception {
    given(bidDetailService.getDetail(anyString())).willReturn(상세(null));

    mockMvc
        .perform(get("/api/bids/" + NO))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data").value(hasKey("demandAgencyCode")))
        .andExpect(jsonPath("$.data.demandAgencyCode").value(nullValue()));
  }
}
