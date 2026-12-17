package com.ssafy.bidalarm.bid.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.bid.dto.BidAttachment;
import com.ssafy.bidalarm.bid.dto.BidDetail;
import com.ssafy.bidalarm.bid.service.BidDetailService;
import com.ssafy.bidalarm.global.config.JacksonConfig;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.global.exception.GlobalExceptionHandler;
import com.ssafy.bidalarm.watch.mapper.WatchMapper;
import com.ssafy.bidalarm.watch.service.WatchedBidMarker;
import java.net.URI;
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

/** FR-BID-03.4 GET /api/bids/{bidNo}. */
@WebMvcTest(BidDetailController.class)
@Import({GlobalExceptionHandler.class, JacksonConfig.class, WatchedBidMarker.class})
class BidDetailControllerTest {

  private static final String NO = "R26BK01736987";

  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;

  @MockitoBean BidDetailService bidDetailService;
  @MockitoBean WatchMapper watchMapper;

  private static BidDetail 상세(
      LocalDateTime closeAt,
      LocalDateTime openAt,
      LocalDateTime collectedAt,
      List<BidAttachment> attachments) {
    return 상세(closeAt, openAt, null, collectedAt, attachments);
  }

  private static BidDetail 상세(
      LocalDateTime closeAt,
      LocalDateTime openAt,
      LocalDateTime noticedAt,
      LocalDateTime collectedAt,
      List<BidAttachment> attachments) {
    return new BidDetail(
        NO,
        "000",
        "도로 보수 공사",
        "ACTIVE",
        null,
        null,
        null,
        null,
        1_000_000L,
        900_000L,
        closeAt,
        openAt,
        noticedAt,
        null,
        null,
        false,
        null,
        attachments,
        collectedAt,
        false,
        null,
        null,
        null,
        null);
  }

  private static BidDetail 널_상세() {
    return 상세(null, null, null, List.of());
  }

  @Test
  void 인증_없이_호출하면_200이고_success_true_error_null이고_서비스에_번호가_그대로_간다() throws Exception {
    given(bidDetailService.getDetail(NO)).willReturn(널_상세());

    mockMvc
        .perform(get("/api/bids/" + NO))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.error").value(nullValue()));

    verify(bidDetailService).getDetail("R26BK01736987");
  }

  @Test
  void 인코딩된_공백이_붙은_번호도_가공_없이_서비스로_넘어간다() throws Exception {
    given(bidDetailService.getDetail(anyString())).willReturn(널_상세());

    mockMvc.perform(get(URI.create("/api/bids/%20r26bk01773383%20"))).andExpect(status().isOk());

    verify(bidDetailService).getDetail(" r26bk01773383 ");
  }

  @Test
  void data의_키는_정확히_24개이고_null_값도_키가_남는다() throws Exception {
    given(bidDetailService.getDetail(NO)).willReturn(널_상세());

    Map<String, Object> data = 응답_data();

    assertThat(data.keySet())
        .containsExactlyInAnyOrder(
            "bidNoticeNo",
            "bidNoticeOrd",
            "title",
            "status",
            "noticeKind",
            "demandAgencyCode",
            "demandAgencyName",
            "noticeAgencyName",
            "estimatedPrice",
            "budgetAmount",
            "closeAt",
            "openAt",
            "noticedAt",
            "contractMethod",
            "awardMethodName",
            "isNegotiation",
            "detailUrl",
            "attachments",
            "collectedAt",
            "watched",
            "memo",
            "watchId",
            "preSpecNo",
            "preSpecLeadDays");
    assertThat(data.get("status")).isEqualTo("ACTIVE");
    assertThat(data.get("watched")).isEqualTo(false);
    assertThat(data.get("memo")).isNull();
    assertThat(data.get("noticeKind")).isNull();
    assertThat(data.get("collectedAt")).isNull();
    assertThat(data.get("noticedAt")).isNull();
    assertThat(data.get("attachments")).isEqualTo(List.of());
  }

  @Test
  void 사전규격_값이_있으면_preSpecNo와_preSpecLeadDays가_그대로_나간다() throws Exception {
    given(bidDetailService.getDetail(NO)).willReturn(널_상세().withPreSpec("R26BD00271850", 14));

    mockMvc
        .perform(get("/api/bids/" + NO))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.preSpecNo").value("R26BD00271850"))
        .andExpect(jsonPath("$.data.preSpecLeadDays").value(14));
  }

  @Test
  void 시각은_KST_오프셋이_붙은_ISO로_나가고_첨부는_순서와_null_파일명이_유지된다() throws Exception {
    LocalDateTime close = LocalDateTime.of(2026, 11, 11, 10, 0);
    given(bidDetailService.getDetail(NO))
        .willReturn(
            상세(
                close,
                close,
                LocalDateTime.of(2026, 12, 3, 10, 0),
                List.of(
                    new BidAttachment("공고문.pdf", "https://example.com/a"),
                    new BidAttachment(null, "https://example.com/b"))));

    mockMvc
        .perform(get("/api/bids/" + NO))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.closeAt").value("2026-11-11T10:00:00+09:00"))
        .andExpect(jsonPath("$.data.openAt").value("2026-11-11T10:00:00+09:00"))
        .andExpect(jsonPath("$.data.collectedAt").value("2026-12-03T10:00:00+09:00"))
        .andExpect(jsonPath("$.data.attachments[0].fileName").value("공고문.pdf"))
        .andExpect(jsonPath("$.data.attachments[0].url").value("https://example.com/a"))
        .andExpect(jsonPath("$.data.attachments[1]").value(hasKey("fileName")))
        .andExpect(jsonPath("$.data.attachments[1].fileName").value(nullValue()))
        .andExpect(jsonPath("$.data.attachments[1].url").value("https://example.com/b"));
  }

  @Test
  void 공고일시는_KST_오프셋이_붙은_ISO로_나간다() throws Exception {
    given(bidDetailService.getDetail(NO))
        .willReturn(상세(null, null, LocalDateTime.of(2026, 12, 5, 14, 0), null, List.of()));

    mockMvc
        .perform(get("/api/bids/" + NO))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.noticedAt").value("2026-12-05T14:00:00+09:00"));
  }

  @Test
  void 공고가_없으면_404_BID_NOT_FOUND이다() throws Exception {
    given(bidDetailService.getDetail("R26BK00000000"))
        .willThrow(new BusinessException(ErrorCode.BID_NOT_FOUND));

    mockMvc
        .perform(get("/api/bids/R26BK00000000"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.data").value(nullValue()))
        .andExpect(jsonPath("$.error.code").value("BID_NOT_FOUND"));
  }

  @Test
  void 공백뿐인_번호는_서비스가_400_INVALID_INPUT을_던진다() throws Exception {
    given(bidDetailService.getDetail(anyString()))
        .willThrow(new BusinessException(ErrorCode.INVALID_INPUT));

    mockMvc
        .perform(get(URI.create("/api/bids/%20%20%20")))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));

    verify(bidDetailService).getDetail("   ");
  }

  @Test
  void 서비스가_예외를_던지면_500_INTERNAL_ERROR이다() throws Exception {
    given(bidDetailService.getDetail(NO)).willThrow(new RuntimeException("DB 오류"));

    mockMvc
        .perform(get("/api/bids/" + NO))
        .andExpect(status().isInternalServerError())
        .andExpect(jsonPath("$.error.code").value("INTERNAL_ERROR"));
  }

  @Test
  void 번호_없이_목록_경로로_호출하면_상세_서비스는_불리지_않는다() throws Exception {
    mockMvc.perform(get("/api/bids"));

    verifyNoInteractions(bidDetailService);
  }

  @SuppressWarnings("unchecked")
  private Map<String, Object> 응답_data() throws Exception {
    String body =
        mockMvc
            .perform(get("/api/bids/" + NO))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString(StandardCharsets.UTF_8);
    return (Map<String, Object>) objectMapper.readValue(body, Map.class).get("data");
  }
}
