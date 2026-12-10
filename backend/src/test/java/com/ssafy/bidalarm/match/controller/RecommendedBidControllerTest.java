package com.ssafy.bidalarm.match.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.config.JacksonConfig;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.global.exception.GlobalExceptionHandler;
import com.ssafy.bidalarm.match.dto.RecommendedBidResponse;
import com.ssafy.bidalarm.match.dto.RecommendedBidSummary;
import com.ssafy.bidalarm.match.service.RecommendedBidService;
import com.ssafy.bidalarm.match.service.RecommendedBidSort;
import com.ssafy.bidalarm.watch.mapper.WatchMapper;
import com.ssafy.bidalarm.watch.service.WatchedBidMarker;
import java.time.LocalDateTime;
import java.util.ArrayList;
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

/** FR-MATCH-01.5 GET /api/bids/recommended (컨트롤러). */
@WebMvcTest(RecommendedBidController.class)
@Import({GlobalExceptionHandler.class, JacksonConfig.class, WatchedBidMarker.class})
class RecommendedBidControllerTest {

  private static final AuthMember MEMBER = new AuthMember(1L, 10L, "REPRESENTATIVE");

  @Autowired MockMvc mockMvc;

  @MockitoBean RecommendedBidService recommendedBidService;
  @MockitoBean WatchMapper watchMapper;

  private static RecommendedBidSummary 카드(String no, int score) {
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
        score,
        List.of(),
        null);
  }

  private static RecommendedBidResponse 응답(RecommendedBidSummary... 카드들) {
    return new RecommendedBidResponse(
        List.of(카드들), 1, 20, 카드들.length, 0, LocalDateTime.of(2026, 12, 2, 8, 0));
  }

  private ResultActions 호출(String... 이름_값) throws Exception {
    var req = get("/api/bids/recommended");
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
    given(recommendedBidService.recommend(any(), any(), anyInt(), anyInt()))
        .willReturn(응답(카드("A", 2)));

    호출().andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.error").doesNotExist())
        .andExpect(jsonPath("$.data.preSpecs").doesNotExist())
        .andExpect(jsonPath("$.data.items.length()").value(1))
        .andExpect(jsonPath("$.data.items[0].score").value(2))
        .andExpect(jsonPath("$.data.page").value(1))
        .andExpect(jsonPath("$.data.size").value(20))
        .andExpect(jsonPath("$.data.totalCount").value(1))
        .andExpect(jsonPath("$.data.collectedAt").value("2026-12-02T08:00:00+09:00"));

    verify(recommendedBidService).recommend(MEMBER, RecommendedBidSort.SCORE, 1, 20);
  }

  // FR-BID-01.23 케이스 9
  @Test
  void 서비스가_돌려준_이번_주_마감_수가_totalCount_다음_순서로_나간다() throws Exception {
    given(recommendedBidService.recommend(any(), any(), anyInt(), anyInt()))
        .willReturn(
            new RecommendedBidResponse(
                List.of(카드("A", 2)), 1, 20, 1, 2, LocalDateTime.of(2026, 12, 2, 8, 0)));

    String body =
        호출().andExpect(status().isOk())
            .andExpect(jsonPath("$.data.closingThisWeekCount").value(2))
            .andReturn()
            .getResponse()
            .getContentAsString();

    List<String> keys = new ArrayList<>();
    new ObjectMapper().readTree(body).get("data").fieldNames().forEachRemaining(keys::add);
    assertThat(keys)
        .containsExactly(
            "items", "page", "size", "totalCount", "closingThisWeekCount", "collectedAt");
  }

  // 케이스 3
  @Test
  void page와_size가_빈_값이면_기본값_1_20이_간다() throws Exception {
    given(recommendedBidService.recommend(any(), any(), anyInt(), anyInt()))
        .willReturn(응답(카드("A", 2)));

    호출("page", "", "size", "").andExpect(status().isOk());

    verify(recommendedBidService).recommend(MEMBER, RecommendedBidSort.SCORE, 1, 20);
  }

  // 케이스 4
  @ParameterizedTest
  @CsvSource({"3,100", "1,1"})
  void 경계값_page_size는_200이고_그대로_서비스에_간다(int page, int size) throws Exception {
    given(recommendedBidService.recommend(any(), any(), anyInt(), anyInt()))
        .willReturn(응답(카드("A", 2)));

    호출("page", String.valueOf(page), "size", String.valueOf(size)).andExpect(status().isOk());

    verify(recommendedBidService).recommend(MEMBER, RecommendedBidSort.SCORE, page, size);
  }

  // 케이스 5
  @ParameterizedTest
  @CsvSource({"page,0", "page,-1", "page,abc", "size,0", "size,101"})
  void 형식이_틀린_page_size는_400_INVALID_INPUT이고_서비스를_안_부른다(String 이름, String 값) throws Exception {
    호출(이름, 값)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));

    verifyNoInteractions(recommendedBidService);
  }

  // 케이스 6
  @Test
  void 회사가_찜한_공고만_watched_true로_나간다() throws Exception {
    given(recommendedBidService.recommend(any(), any(), anyInt(), anyInt()))
        .willReturn(응답(카드("A", 2), 카드("B", 1)));
    given(watchMapper.findWatchedBidNos(10L, List.of("A", "B"))).willReturn(List.of("A"));

    호출().andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items[0].watched").value(true))
        .andExpect(jsonPath("$.data.items[1].watched").value(false));
  }

  // 케이스 7
  @Test
  void sort를_생략하면_SCORE가_서비스에_간다() throws Exception {
    given(recommendedBidService.recommend(any(), any(), anyInt(), anyInt()))
        .willReturn(응답(카드("A", 2)));

    호출().andExpect(status().isOk());

    verify(recommendedBidService).recommend(MEMBER, RecommendedBidSort.SCORE, 1, 20);
  }

  // 케이스 7
  @Test
  void sort가_빈_값이면_SCORE가_서비스에_간다() throws Exception {
    given(recommendedBidService.recommend(any(), any(), anyInt(), anyInt()))
        .willReturn(응답(카드("A", 2)));

    호출("sort", "").andExpect(status().isOk());

    verify(recommendedBidService).recommend(MEMBER, RecommendedBidSort.SCORE, 1, 20);
  }

  // 케이스 7
  @ParameterizedTest
  @CsvSource({"score,SCORE", "closeAt,CLOSE_AT", "price,PRICE"})
  void sort가_score_closeAt_price면_해당_정렬이_서비스에_간다(String 값, RecommendedBidSort 기대) throws Exception {
    given(recommendedBidService.recommend(any(), any(), anyInt(), anyInt()))
        .willReturn(응답(카드("A", 2)));

    호출("sort", 값).andExpect(status().isOk());

    verify(recommendedBidService).recommend(MEMBER, 기대, 1, 20);
  }

  // 케이스 7
  @Test
  void sort와_size를_함께_주면_둘_다_서비스에_간다() throws Exception {
    given(recommendedBidService.recommend(any(), any(), anyInt(), anyInt()))
        .willReturn(응답(카드("A", 2)));

    호출("sort", "closeAt", "size", "3").andExpect(status().isOk());

    verify(recommendedBidService).recommend(MEMBER, RecommendedBidSort.CLOSE_AT, 1, 3);
  }

  // 케이스 8
  @ParameterizedTest
  @CsvSource({"latest", "CLOSEAT", "abc", "CLOSE_AT"})
  void 허용되지_않은_sort는_400_INVALID_INPUT이고_서비스를_안_부른다(String 값) throws Exception {
    호출("sort", 값)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));

    verifyNoInteractions(recommendedBidService);
  }

  // 케이스 7
  @Test
  void 서비스가_401을_던지면_401_UNAUTHORIZED_공통응답이다() throws Exception {
    given(recommendedBidService.recommend(any(), any(), anyInt(), anyInt()))
        .willThrow(new BusinessException(ErrorCode.UNAUTHORIZED));

    호출().andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
  }
}
