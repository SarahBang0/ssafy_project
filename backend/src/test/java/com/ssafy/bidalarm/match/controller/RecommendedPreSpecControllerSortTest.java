package com.ssafy.bidalarm.match.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.config.JacksonConfig;
import com.ssafy.bidalarm.global.exception.GlobalExceptionHandler;
import com.ssafy.bidalarm.match.dto.RecommendedPreSpecResponse;
import com.ssafy.bidalarm.match.service.RecommendedPreSpecService;
import com.ssafy.bidalarm.match.service.RecommendedPreSpecSort;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** FR-MATCH-01.28 GET /api/pre-specs/recommended sort (컨트롤러). */
@WebMvcTest(RecommendedPreSpecController.class)
@Import({GlobalExceptionHandler.class, JacksonConfig.class})
class RecommendedPreSpecControllerSortTest {

  private static final AuthMember MEMBER = new AuthMember(1L, 10L, "REPRESENTATIVE");
  private static final String PATH = "/api/pre-specs/recommended";

  @Autowired MockMvc mockMvc;

  @MockitoBean RecommendedPreSpecService recommendedPreSpecService;

  private static RecommendedPreSpecResponse 빈_응답() {
    return new RecommendedPreSpecResponse(
        List.of(), 1, 20, 0, LocalDateTime.of(2026, 12, 2, 8, 0));
  }

  private ResultActions 호출(String... 이름_값) throws Exception {
    var req = get(PATH);
    for (int i = 0; i < 이름_값.length; i += 2) {
      req = req.param(이름_값[i], 이름_값[i + 1]);
    }
    return mockMvc.perform(
        req.with(
            authentication(
                UsernamePasswordAuthenticationToken.authenticated(MEMBER, null, List.of()))));
  }

  // 케이스 7
  @Test
  void sort를_생략하면_SCORE가_서비스에_간다() throws Exception {
    given(recommendedPreSpecService.recommend(any(), any(), anyInt(), anyInt()))
        .willReturn(빈_응답());

    호출().andExpect(status().isOk());

    verify(recommendedPreSpecService).recommend(MEMBER, RecommendedPreSpecSort.SCORE, 1, 20);
  }

  // 케이스 7
  @Test
  void sort가_빈_값이면_SCORE가_서비스에_간다() throws Exception {
    given(recommendedPreSpecService.recommend(any(), any(), anyInt(), anyInt()))
        .willReturn(빈_응답());

    호출("sort", "").andExpect(status().isOk());

    verify(recommendedPreSpecService).recommend(MEMBER, RecommendedPreSpecSort.SCORE, 1, 20);
  }

  // 케이스 7
  @ParameterizedTest
  @CsvSource({"score,SCORE", "latest,LATEST", "closeAt,CLOSE_AT", "price,PRICE"})
  void sort가_score_latest_closeAt_price면_해당_정렬이_서비스에_간다(String 값, RecommendedPreSpecSort 기대)
      throws Exception {
    given(recommendedPreSpecService.recommend(any(), any(), anyInt(), anyInt()))
        .willReturn(빈_응답());

    호출("sort", 값).andExpect(status().isOk());

    verify(recommendedPreSpecService).recommend(MEMBER, 기대, 1, 20);
  }

  // 케이스 8
  @ParameterizedTest
  @CsvSource({"CLOSEAT", "abc"})
  void 허용되지_않은_sort는_400_INVALID_INPUT이고_서비스를_안_부른다(String 값) throws Exception {
    호출("sort", 값)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));

    verifyNoInteractions(recommendedPreSpecService);
  }
}
