package com.ssafy.bidalarm.prespec.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.bid.dto.BidAttachment;
import com.ssafy.bidalarm.global.config.JacksonConfig;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.global.exception.GlobalExceptionHandler;
import com.ssafy.bidalarm.prespec.dto.PreSpecDetail;
import com.ssafy.bidalarm.prespec.service.PreSpecDetailService;
import com.ssafy.bidalarm.watch.mapper.WatchMapper;
import com.ssafy.bidalarm.watch.service.WatchedPreSpecMarker;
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

/** FR-PRESPEC-01.5 GET /api/pre-specs/{preSpecNo}. */
@WebMvcTest(PreSpecDetailController.class)
@Import({GlobalExceptionHandler.class, JacksonConfig.class, WatchedPreSpecMarker.class})
class PreSpecDetailControllerTest {

  private static final String NO = "R26BD00271675";

  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;

  @MockitoBean PreSpecDetailService preSpecDetailService;
  @MockitoBean WatchMapper watchMapper;

  private static PreSpecDetail 상세(
      LocalDateTime opinionCloseAt,
      LocalDateTime registeredAt,
      LocalDateTime deliveryDeadline,
      LocalDateTime collectedAt,
      List<BidAttachment> attachments) {
    return new PreSpecDetail(
        NO,
        "정보시스템 구축 사전규격",
        null,
        null,
        null,
        null,
        opinionCloseAt,
        registeredAt,
        List.of(),
        attachments,
        null,
        deliveryDeadline,
        collectedAt,
        false,
        null);
  }

  private static PreSpecDetail 널_상세() {
    return 상세(null, null, null, null, List.of());
  }

  @Test
  void 인증_없이_호출하면_200이고_success_true_error_null이고_서비스에_번호가_간다() throws Exception {
    given(preSpecDetailService.getDetail(NO)).willReturn(널_상세());

    mockMvc
        .perform(get("/api/pre-specs/" + NO))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.error").value(nullValue()));

    verify(preSpecDetailService).getDetail("R26BD00271675");
  }

  @Test
  void 인코딩된_공백이_붙은_번호도_가공_없이_서비스로_넘어간다() throws Exception {
    given(preSpecDetailService.getDetail(anyString())).willReturn(널_상세());

    mockMvc
        .perform(get(URI.create("/api/pre-specs/%20r26bd00271675%20")))
        .andExpect(status().isOk());

    verify(preSpecDetailService).getDetail(" r26bd00271675 ");
  }

  @Test
  void data의_키는_정확히_15개이고_null_값도_키가_남고_빈_목록은_빈_배열이다() throws Exception {
    given(preSpecDetailService.getDetail(NO)).willReturn(널_상세());

    Map<String, Object> data = 응답_data();

    assertThat(data.keySet())
        .containsExactlyInAnyOrder(
            "preSpecNo",
            "title",
            "orderAgencyName",
            "demandAgencyName",
            "agencyCode",
            "budgetAmount",
            "opinionCloseAt",
            "registeredAt",
            "bidNoticeNos",
            "attachments",
            "deliveryDays",
            "deliveryDeadline",
            "collectedAt",
            "watched",
            "memo");
    assertThat(data.get("orderAgencyName")).isNull();
    assertThat(data.get("budgetAmount")).isNull();
    assertThat(data.get("opinionCloseAt")).isNull();
    assertThat(data.get("deliveryDays")).isNull();
    assertThat(data.get("collectedAt")).isNull();
    assertThat(data.get("memo")).isNull();
    assertThat(data.get("attachments")).isEqualTo(List.of());
    assertThat(data.get("bidNoticeNos")).isEqualTo(List.of());
  }

  @Test
  void 날짜는_KST_오프셋이_붙은_ISO로_나가고_첨부는_순서와_null_파일명이_유지된다() throws Exception {
    LocalDateTime at = LocalDateTime.of(2026, 9, 12, 23, 59);
    given(preSpecDetailService.getDetail(NO))
        .willReturn(
            상세(
                at,
                at,
                at,
                at,
                List.of(
                    new BidAttachment("규격서.hwp", "https://example.com/a"),
                    new BidAttachment(null, "https://example.com/b"))));

    mockMvc
        .perform(get("/api/pre-specs/" + NO))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.opinionCloseAt").value("2026-09-12T23:59:00+09:00"))
        .andExpect(jsonPath("$.data.registeredAt").value("2026-09-12T23:59:00+09:00"))
        .andExpect(jsonPath("$.data.deliveryDeadline").value("2026-09-12T23:59:00+09:00"))
        .andExpect(jsonPath("$.data.collectedAt").value("2026-09-12T23:59:00+09:00"))
        .andExpect(jsonPath("$.data.attachments[0].fileName").value("규격서.hwp"))
        .andExpect(jsonPath("$.data.attachments[0].url").value("https://example.com/a"))
        .andExpect(jsonPath("$.data.attachments[1].fileName").value(nullValue()))
        .andExpect(jsonPath("$.data.attachments[1].url").value("https://example.com/b"));
  }

  @Test
  void 사전규격이_없으면_404_PRE_SPEC_NOT_FOUND이다() throws Exception {
    given(preSpecDetailService.getDetail(NO))
        .willThrow(new BusinessException(ErrorCode.PRE_SPEC_NOT_FOUND));

    mockMvc
        .perform(get("/api/pre-specs/" + NO))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.data").value(nullValue()))
        .andExpect(jsonPath("$.error.code").value("PRE_SPEC_NOT_FOUND"));
  }

  @Test
  void 공백뿐인_번호는_서비스가_400_INVALID_INPUT을_던진다() throws Exception {
    given(preSpecDetailService.getDetail(anyString()))
        .willThrow(new BusinessException(ErrorCode.INVALID_INPUT));

    mockMvc
        .perform(get(URI.create("/api/pre-specs/%20")))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }

  @Test
  void 서비스가_예외를_던지면_500_INTERNAL_ERROR이다() throws Exception {
    given(preSpecDetailService.getDetail(anyString())).willThrow(new RuntimeException("DB 오류"));

    mockMvc
        .perform(get(URI.create("/api/pre-specs/%20")))
        .andExpect(status().isInternalServerError())
        .andExpect(jsonPath("$.error.code").value("INTERNAL_ERROR"));
  }

  // 8
  @Test
  void 서비스가_준_agencyCode가_data에_그대로_나온다() throws Exception {
    PreSpecDetail base = 널_상세();
    given(preSpecDetailService.getDetail(NO))
        .willReturn(
            new PreSpecDetail(
                base.preSpecNo(),
                base.title(),
                null,
                "강남구",
                "A1",
                null,
                null,
                null,
                List.of(),
                List.of(),
                null,
                null,
                null,
                false,
                null));

    mockMvc
        .perform(get("/api/pre-specs/" + NO))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.agencyCode").value("A1"));
  }

  @SuppressWarnings("unchecked")
  private Map<String, Object> 응답_data() throws Exception {
    String body =
        mockMvc
            .perform(get("/api/pre-specs/" + NO))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString(StandardCharsets.UTF_8);
    return (Map<String, Object>) objectMapper.readValue(body, Map.class).get("data");
  }
}
