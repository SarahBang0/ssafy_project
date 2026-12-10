package com.ssafy.bidalarm.match.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.BDDMockito.given;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.config.JacksonConfig;
import com.ssafy.bidalarm.global.exception.GlobalExceptionHandler;
import com.ssafy.bidalarm.match.dto.RecommendedBidResponse;
import com.ssafy.bidalarm.match.dto.RecommendedBidSummary;
import com.ssafy.bidalarm.match.service.RecommendedBidService;
import com.ssafy.bidalarm.watch.mapper.WatchMapper;
import com.ssafy.bidalarm.watch.service.WatchedBidMarker;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** FR-MATCH-02.2 GET /api/bids/recommended 응답의 matchedKeywords · matchedCategory 키 */
@WebMvcTest(RecommendedBidController.class)
@Import({GlobalExceptionHandler.class, JacksonConfig.class, WatchedBidMarker.class})
class RecommendedBidControllerMatchedTest {

  private static final AuthMember MEMBER = new AuthMember(1L, 10L, "REPRESENTATIVE");

  @Autowired MockMvc mockMvc;

  @MockitoBean RecommendedBidService recommendedBidService;
  @MockitoBean WatchMapper watchMapper;

  private static RecommendedBidSummary 카드(String no, List<String> keywords, String category) {
    return new RecommendedBidSummary(
        no,
        "000",
        "제목-" + no,
        "기관",
        1000L,
        2000L,
        null,
        "일반공고",
        false,
        false,
        1,
        keywords,
        category);
  }

  @Test
  void 두_키가_빈_값이어도_늘_있고_항목_키_순서가_정해진_대로다() throws Exception {
    given(recommendedBidService.recommend(any(), any(), anyInt(), anyInt()))
        .willReturn(
            new RecommendedBidResponse(
                List.of(카드("A", List.of("AI"), null), 카드("B", List.of(), "소프트웨어개발")),
                1,
                20,
                2,
                0,
                LocalDateTime.of(2026, 12, 2, 8, 0)));

    String body =
        mockMvc
            .perform(
                get("/api/bids/recommended")
                    .with(
                        authentication(
                            UsernamePasswordAuthenticationToken.authenticated(
                                MEMBER, null, List.of()))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.items[0].matchedKeywords[0]").value("AI"))
            .andExpect(jsonPath("$.data.items[0].matchedCategory").value((Object) null))
            .andExpect(jsonPath("$.data.items[1].matchedKeywords.length()").value(0))
            .andExpect(jsonPath("$.data.items[1].matchedCategory").value("소프트웨어개발"))
            .andReturn()
            .getResponse()
            .getContentAsString();

    JsonNode item = new ObjectMapper().readTree(body).get("data").get("items").get(0);
    assertThat(item.has("matchedCategory")).isTrue();
    List<String> keys = new ArrayList<>();
    item.fieldNames().forEachRemaining(keys::add);
    assertThat(keys)
        .containsExactly(
            "bidNoticeNo",
            "bidNoticeOrd",
            "title",
            "demandAgencyName",
            "estimatedPrice",
            "budgetAmount",
            "closeAt",
            "noticeKind",
            "isNegotiation",
            "watched",
            "score",
            "matchedKeywords",
            "matchedCategory");
  }
}
