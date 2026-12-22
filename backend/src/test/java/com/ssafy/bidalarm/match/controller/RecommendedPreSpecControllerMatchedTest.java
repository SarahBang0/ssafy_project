package com.ssafy.bidalarm.match.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.BDDMockito.given;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.config.JacksonConfig;
import com.ssafy.bidalarm.global.exception.GlobalExceptionHandler;
import com.ssafy.bidalarm.match.dto.RecommendedPreSpecResponse;
import com.ssafy.bidalarm.match.dto.RecommendedPreSpecSummary;
import com.ssafy.bidalarm.match.service.RecommendedPreSpecService;
import com.ssafy.bidalarm.match.service.RecommendedPreSpecSort;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** FR-MATCH-02.4 GET /api/pre-specs/recommended 항목 JSON의 matchedKeywords */
@WebMvcTest(RecommendedPreSpecController.class)
@Import({GlobalExceptionHandler.class, JacksonConfig.class})
class RecommendedPreSpecControllerMatchedTest {

  private static final AuthMember MEMBER = new AuthMember(1L, 10L, "REPRESENTATIVE");

  @Autowired MockMvc mockMvc;

  @MockitoBean RecommendedPreSpecService recommendedPreSpecService;

  private static RecommendedPreSpecSummary 카드(String no, List<String> matched) {
    return new RecommendedPreSpecSummary(
        no,
        "제목-" + no,
        "기관",
        1000L,
        LocalDateTime.of(2026, 12, 10, 18, 0),
        LocalDateTime.of(2026, 12, 1, 9, 30),
        null,
        false,
        matched);
  }

  @Test
  @DisplayName("5. 항목 JSON에 matchedKeywords가 마지막 키로 있고 빈 배열도 키가 있으며 score는 없다")
  void 항목_JSON에_matchedKeywords가_있다() throws Exception {
    given(recommendedPreSpecService.recommend(any(), any(), anyInt(), anyInt()))
        .willReturn(
            new RecommendedPreSpecResponse(
                List.of(카드("A", List.of("AI")), 카드("B", List.of())),
                1,
                20,
                2,
                LocalDateTime.of(2026, 12, 2, 8, 0)));

    mockMvc
        .perform(
            get("/api/pre-specs/recommended")
                .with(
                    authentication(
                        UsernamePasswordAuthenticationToken.authenticated(
                            MEMBER, null, List.of()))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items[0].matchedKeywords[0]").value("AI"))
        .andExpect(jsonPath("$.data.items[1].matchedKeywords").isArray())
        .andExpect(jsonPath("$.data.items[1].matchedKeywords.length()").value(0))
        .andExpect(jsonPath("$.data.items[0].score").doesNotExist())
        .andExpect(jsonPath("$.data.items[0].watched").value(false))
        .andExpect(jsonPath("$.data.items[0].preSpecNo").value("A"));
  }
}
