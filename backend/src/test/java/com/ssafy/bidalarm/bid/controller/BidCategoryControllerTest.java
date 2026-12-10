package com.ssafy.bidalarm.bid.controller;

import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.bid.dto.BidCategoryFilterRequest;
import com.ssafy.bidalarm.bid.dto.BidCategoryGroup;
import com.ssafy.bidalarm.bid.dto.BidCategoryItem;
import com.ssafy.bidalarm.bid.dto.BidCategoryResponse;
import com.ssafy.bidalarm.bid.service.BidCategoryService;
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
import org.springframework.test.web.servlet.MockMvc;

/** FR-BID-02.20 GET /api/bids/categories. 상세 컨트롤러와 같은 컨텍스트에서 경로 충돌도 본다. */
@WebMvcTest({BidCategoryController.class, BidDetailController.class})
@Import({GlobalExceptionHandler.class, JacksonConfig.class, WatchedBidMarker.class})
class BidCategoryControllerTest {

  private static final String URL = "/api/bids/categories";

  @Autowired MockMvc mockMvc;

  @MockitoBean BidCategoryService bidCategoryService;
  @MockitoBean BidDetailService bidDetailService;
  @MockitoBean WatchMapper watchMapper;

  @Test
  void 인증_없이_호출하면_200이고_묶음과_기준_시각이_내려온다() throws Exception {
    given(bidCategoryService.read(BidCategoryFilterRequest.empty()))
        .willReturn(
            new BidCategoryResponse(
                List.of(
                    new BidCategoryGroup("X", 3, List.of(new BidCategoryItem("SW 및 시스템 개발", 3)))),
                LocalDateTime.of(2026, 12, 3, 8, 0)));

    mockMvc
        .perform(get(URL))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.groups[0].largeName").value("X"))
        .andExpect(jsonPath("$.data.groups[0].count").value(3))
        .andExpect(jsonPath("$.data.groups[0].categories[0].name").value("SW 및 시스템 개발"))
        .andExpect(jsonPath("$.data.groups[0].categories[0].count").value(3))
        .andExpect(jsonPath("$.data.collectedAt").value("2026-12-03T08:00:00+09:00"));
  }

  @Test
  void 대분류와_기준_시각이_null이어도_키는_남고_값은_null이다() throws Exception {
    given(bidCategoryService.read(BidCategoryFilterRequest.empty()))
        .willReturn(
            new BidCategoryResponse(
                List.of(new BidCategoryGroup(null, 1, List.of(new BidCategoryItem("기타", 1)))),
                null));

    mockMvc
        .perform(get(URL))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.groups[0]").value(hasKey("largeName")))
        .andExpect(jsonPath("$.data.groups[0].largeName").value(nullValue()))
        .andExpect(jsonPath("$.data").value(hasKey("collectedAt")))
        .andExpect(jsonPath("$.data.collectedAt").value(nullValue()));
  }

  @Test
  void 모르는_쿼리_파라미터가_붙어도_200이고_서비스는_한_번_부른다() throws Exception {
    given(bidCategoryService.read(BidCategoryFilterRequest.empty()))
        .willReturn(new BidCategoryResponse(List.of(), null));

    mockMvc.perform(get(URL).param("foo", "1").param("category", "x")).andExpect(status().isOk());

    verify(bidCategoryService, times(1)).read(BidCategoryFilterRequest.empty());
  }

  @Test
  void 서비스가_예기치_못한_예외를_던지면_500_INTERNAL_ERROR이다() throws Exception {
    given(bidCategoryService.read(BidCategoryFilterRequest.empty()))
        .willThrow(new RuntimeException("boom"));

    mockMvc
        .perform(get(URL))
        .andExpect(status().isInternalServerError())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INTERNAL_ERROR"));
  }

  @Test
  void 상세_컨트롤러와_같이_있어도_categories는_분류_서비스로_가고_상세_서비스는_안_부른다() throws Exception {
    given(bidCategoryService.read(BidCategoryFilterRequest.empty()))
        .willReturn(new BidCategoryResponse(List.of(), null));

    mockMvc.perform(get(URL));

    verify(bidCategoryService).read(BidCategoryFilterRequest.empty());
    verifyNoInteractions(bidDetailService);
  }
}
