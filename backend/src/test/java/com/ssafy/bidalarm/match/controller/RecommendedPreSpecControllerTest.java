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
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.global.exception.GlobalExceptionHandler;
import com.ssafy.bidalarm.match.dto.RecommendedPreSpecResponse;
import com.ssafy.bidalarm.match.dto.RecommendedPreSpecSummary;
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

/** FR-MATCH-01.8 GET /api/pre-specs/recommended (컨트롤러). */
@WebMvcTest(RecommendedPreSpecController.class)
@Import({GlobalExceptionHandler.class, JacksonConfig.class})
class RecommendedPreSpecControllerTest {

  private static final AuthMember MEMBER = new AuthMember(1L, 10L, "REPRESENTATIVE");
  private static final String PATH = "/api/pre-specs/recommended";

  @Autowired MockMvc mockMvc;

  @MockitoBean RecommendedPreSpecService recommendedPreSpecService;

  private static RecommendedPreSpecResponse 응답() {
    RecommendedPreSpecSummary 카드 =
        new RecommendedPreSpecSummary(
            "R26BD00000001",
            "AI 시스템 구축 사전규격",
            "국세청",
            1500000000L,
            LocalDateTime.of(2026, 12, 10, 18, 0),
            LocalDateTime.of(2026, 12, 1, 9, 30),
            "https://example.com/spec.hwp",
            false,
            List.of());
    return new RecommendedPreSpecResponse(
        List.of(카드), 1, 20, 1, LocalDateTime.of(2026, 12, 2, 8, 0));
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

  // 케이스 2
  @Test
  void 파라미터_없이_호출하면_200_공통응답이고_서비스에_회원_1_20이_간다() throws Exception {
    given(recommendedPreSpecService.recommend(any(), any(), anyInt(), anyInt())).willReturn(응답());

    호출().andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.error").doesNotExist())
        .andExpect(jsonPath("$.data.items.length()").value(1))
        .andExpect(jsonPath("$.data.items[0].preSpecNo").value("R26BD00000001"))
        .andExpect(jsonPath("$.data.items[0].title").value("AI 시스템 구축 사전규격"))
        .andExpect(jsonPath("$.data.items[0].demandAgencyName").value("국세청"))
        .andExpect(jsonPath("$.data.items[0].budgetAmount").value(1500000000L))
        .andExpect(jsonPath("$.data.items[0].opinionCloseAt").value("2026-12-10T18:00:00+09:00"))
        .andExpect(jsonPath("$.data.items[0].registeredAt").value("2026-12-01T09:30:00+09:00"))
        .andExpect(jsonPath("$.data.items[0].attachmentUrl").value("https://example.com/spec.hwp"))
        .andExpect(jsonPath("$.data.items[0].watched").value(false))
        .andExpect(jsonPath("$.data.page").value(1))
        .andExpect(jsonPath("$.data.size").value(20))
        .andExpect(jsonPath("$.data.totalCount").value(1))
        .andExpect(jsonPath("$.data.collectedAt").value("2026-12-02T08:00:00+09:00"));

    verify(recommendedPreSpecService).recommend(MEMBER, RecommendedPreSpecSort.SCORE, 1, 20);
  }

  // 케이스 3
  @Test
  void page와_size가_빈_값이면_기본값_1_20이_간다() throws Exception {
    given(recommendedPreSpecService.recommend(any(), any(), anyInt(), anyInt())).willReturn(응답());

    호출("page", "", "size", "").andExpect(status().isOk());

    verify(recommendedPreSpecService).recommend(MEMBER, RecommendedPreSpecSort.SCORE, 1, 20);
  }

  // 케이스 4
  @ParameterizedTest
  @CsvSource({"3,100", "1,1"})
  void 경계값_page_size는_200이고_그대로_서비스에_간다(int page, int size) throws Exception {
    given(recommendedPreSpecService.recommend(any(), any(), anyInt(), anyInt())).willReturn(응답());

    호출("page", String.valueOf(page), "size", String.valueOf(size)).andExpect(status().isOk());

    verify(recommendedPreSpecService).recommend(MEMBER, RecommendedPreSpecSort.SCORE, page, size);
  }

  // 케이스 5
  @ParameterizedTest
  @CsvSource({"page,0", "page,-1", "page,abc", "size,0", "size,101"})
  void 형식이_틀린_page_size는_400_INVALID_INPUT이고_서비스를_안_부른다(String 이름, String 값) throws Exception {
    호출(이름, 값)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));

    verifyNoInteractions(recommendedPreSpecService);
  }

  // 케이스 6
  @Test
  void 서비스가_401을_던지면_401_UNAUTHORIZED_공통응답이다() throws Exception {
    given(recommendedPreSpecService.recommend(any(), any(), anyInt(), anyInt()))
        .willThrow(new BusinessException(ErrorCode.UNAUTHORIZED));

    호출().andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
  }
}
