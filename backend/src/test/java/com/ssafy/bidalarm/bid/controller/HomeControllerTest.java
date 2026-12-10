package com.ssafy.bidalarm.bid.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.bid.dto.BidSummary;
import com.ssafy.bidalarm.bid.dto.HomeResponse;
import com.ssafy.bidalarm.bid.dto.HomeFieldResponse;
import com.ssafy.bidalarm.bid.dto.HomeSectionResponse;
import com.ssafy.bidalarm.bid.dto.HomeTodayResponse;
import com.ssafy.bidalarm.bid.service.HomeService;
import com.ssafy.bidalarm.global.config.JacksonConfig;
import com.ssafy.bidalarm.global.exception.GlobalExceptionHandler;
import com.ssafy.bidalarm.watch.mapper.WatchMapper;
import com.ssafy.bidalarm.watch.service.WatchedBidMarker;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(HomeController.class)
@Import({GlobalExceptionHandler.class, JacksonConfig.class, WatchedBidMarker.class})
class HomeControllerTest {

  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;

  @MockitoBean HomeService homeService;
  @MockitoBean WatchMapper watchMapper;

  private static BidSummary 카드(LocalDateTime closeAt) {
    return new BidSummary(
        "R26BK00000001",
        "000",
        "도로 보수 공사",
        "서울특별시",
        1_000_000L,
        900_000L,
        closeAt,
        "일반공고",
        true,
        false);
  }

  private static HomeResponse 홈(LocalDateTime collectedAt, BidSummary card) {
    return new HomeResponse(
        collectedAt,
        new HomeSectionResponse(1, List.of(card)),
        new HomeTodayResponse(1, List.of(card), List.of()));
  }

  @Test
  void 인증_없이_호출하면_200이고_success_true_error_null이다() throws Exception {
    given(homeService.getHome())
        .willReturn(
            홈(LocalDateTime.of(2026, 12, 3, 10, 0), 카드(LocalDateTime.of(2026, 12, 3, 17, 0))));

    mockMvc
        .perform(get("/api/home"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.error").value(nullValue()));
  }

  @Test
  void data와_구역의_키가_정확히_명세와_같다() throws Exception {
    given(homeService.getHome())
        .willReturn(
            홈(LocalDateTime.of(2026, 12, 3, 10, 0), 카드(LocalDateTime.of(2026, 12, 3, 17, 0))));

    Map<String, Object> data = 응답_data();

    assertThat(data.keySet()).containsExactlyInAnyOrder("collectedAt", "closingSoon", "today");
    assertThat(구역(data, "closingSoon").keySet()).containsExactlyInAnyOrder("totalCount", "items");
    assertThat(구역(data, "today").keySet())
        .containsExactlyInAnyOrder("totalCount", "items", "fields");
  }

  @Test
  void 오늘_구역의_분야_카드는_이름_건수_공고목록이_JSON에_나온다() throws Exception {
    BidSummary card = 카드(LocalDateTime.of(2026, 12, 3, 17, 0));
    given(homeService.getHome())
        .willReturn(
            new HomeResponse(
                LocalDateTime.of(2026, 12, 3, 10, 0),
                new HomeSectionResponse(1, List.of(card)),
                new HomeTodayResponse(
                    1, List.of(card), List.of(new HomeFieldResponse("토목공사", 4, List.of(card))))));

    mockMvc
        .perform(get("/api/home"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.today.fields[0].name").value("토목공사"))
        .andExpect(jsonPath("$.data.today.fields[0].count").value(4))
        .andExpect(jsonPath("$.data.today.fields[0].items[0].bidNoticeNo").value("R26BK00000001"));
  }

  @Test
  void 카드의_키는_정확히_10개이고_isNegotiation_그대로이다() throws Exception {
    given(homeService.getHome())
        .willReturn(
            홈(LocalDateTime.of(2026, 12, 3, 10, 0), 카드(LocalDateTime.of(2026, 12, 3, 17, 0))));

    Map<String, Object> card = 첫_카드(응답_data());

    assertThat(card.keySet())
        .containsExactlyInAnyOrder(
            "bidNoticeNo",
            "bidNoticeOrd",
            "title",
            "demandAgencyName",
            "estimatedPrice",
            "budgetAmount",
            "closeAt",
            "noticeKind",
            "isNegotiation",
            "watched");
  }

  @Test
  void 기준_시각과_마감_시각은_KST_오프셋이_붙은_ISO로_나간다() throws Exception {
    given(homeService.getHome())
        .willReturn(
            홈(LocalDateTime.of(2026, 12, 3, 10, 0), 카드(LocalDateTime.of(2026, 12, 3, 17, 0))));

    mockMvc
        .perform(get("/api/home"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.collectedAt").value("2026-12-03T10:00:00+09:00"))
        .andExpect(jsonPath("$.data.today.items[0].closeAt").value("2026-12-03T17:00:00+09:00"));
  }

  @Test
  void 기준_시각과_카드의_null_값도_키는_남고_값은_null이다() throws Exception {
    BidSummary card =
        new BidSummary("R26BK00000002", "000", "제목", null, null, null, null, null, false, false);
    given(homeService.getHome()).willReturn(홈(null, card));

    mockMvc
        .perform(get("/api/home"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data").value(hasKey("collectedAt")))
        .andExpect(jsonPath("$.data.collectedAt").value(nullValue()))
        .andExpect(jsonPath("$.data.today.items[0]").value(hasKey("demandAgencyName")))
        .andExpect(jsonPath("$.data.today.items[0].demandAgencyName").value(nullValue()))
        .andExpect(jsonPath("$.data.today.items[0]").value(hasKey("noticeKind")))
        .andExpect(jsonPath("$.data.today.items[0].noticeKind").value(nullValue()))
        .andExpect(jsonPath("$.data.today.items[0]").value(hasKey("closeAt")))
        .andExpect(jsonPath("$.data.today.items[0].closeAt").value(nullValue()))
        .andExpect(jsonPath("$.data.today.items[0]").value(hasKey("estimatedPrice")))
        .andExpect(jsonPath("$.data.today.items[0].estimatedPrice").value(nullValue()))
        .andExpect(jsonPath("$.data.today.items[0]").value(hasKey("budgetAmount")))
        .andExpect(jsonPath("$.data.today.items[0].budgetAmount").value(nullValue()));
  }

  @Test
  void 서비스가_예외를_던지면_500_INTERNAL_ERROR이다() throws Exception {
    given(homeService.getHome()).willThrow(new RuntimeException("DB 오류"));

    mockMvc
        .perform(get("/api/home"))
        .andExpect(status().isInternalServerError())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.data").value(nullValue()))
        .andExpect(jsonPath("$.error.code").value("INTERNAL_ERROR"))
        .andExpect(jsonPath("$.error.message").isNotEmpty());
  }

  @SuppressWarnings("unchecked")
  private Map<String, Object> 응답_data() throws Exception {
    String body =
        mockMvc
            .perform(get("/api/home"))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString(StandardCharsets.UTF_8);
    return (Map<String, Object>) objectMapper.readValue(body, Map.class).get("data");
  }

  @SuppressWarnings("unchecked")
  private static Map<String, Object> 구역(Map<String, Object> data, String name) {
    return (Map<String, Object>) data.get(name);
  }

  @SuppressWarnings("unchecked")
  private static Map<String, Object> 첫_카드(Map<String, Object> data) {
    return ((List<Map<String, Object>>) 구역(data, "today").get("items")).get(0);
  }
}
