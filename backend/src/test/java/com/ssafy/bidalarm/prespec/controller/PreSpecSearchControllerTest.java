package com.ssafy.bidalarm.prespec.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.bid.service.BidSort;
import com.ssafy.bidalarm.global.config.JacksonConfig;
import com.ssafy.bidalarm.global.exception.GlobalExceptionHandler;
import com.ssafy.bidalarm.prespec.dto.PreSpecSearchResponse;
import com.ssafy.bidalarm.prespec.dto.PreSpecSummary;
import com.ssafy.bidalarm.prespec.service.PreSpecSearchCondition;
import com.ssafy.bidalarm.prespec.service.PreSpecSearchService;
import com.ssafy.bidalarm.watch.mapper.WatchMapper;
import com.ssafy.bidalarm.watch.service.WatchedPreSpecMarker;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** FR-BID-02.36 GET /api/pre-specs (검사 · 응답). 찜 표시는 PreSpecSearchWatchedTest. */
@WebMvcTest(PreSpecSearchController.class)
@Import({GlobalExceptionHandler.class, JacksonConfig.class, WatchedPreSpecMarker.class})
class PreSpecSearchControllerTest {

  @Autowired MockMvc mockMvc;

  @MockitoBean PreSpecSearchService preSpecSearchService;
  @MockitoBean WatchMapper watchMapper;

  private static PreSpecSearchResponse 빈_응답() {
    return new PreSpecSearchResponse(List.of(), 1, 20, 0, null);
  }

  private void 응답_준비() {
    given(preSpecSearchService.search(any())).willReturn(빈_응답());
  }

  private PreSpecSearchCondition 넘어간_조건() {
    ArgumentCaptor<PreSpecSearchCondition> captor =
        ArgumentCaptor.forClass(PreSpecSearchCondition.class);
    verify(preSpecSearchService).search(captor.capture());
    return captor.getValue();
  }

  private ResultActions 호출(String... 이름_값) throws Exception {
    var req = get("/api/pre-specs");
    for (int i = 0; i < 이름_값.length; i += 2) {
      req = req.param(이름_값[i], 이름_값[i + 1]);
    }
    return mockMvc.perform(req);
  }

  private void 기본값이다(PreSpecSearchCondition c) {
    assertThat(c.getPage()).isEqualTo(1);
    assertThat(c.getSize()).isEqualTo(20);
    assertThat(c.getSort()).isEqualTo(BidSort.LATEST);
    assertThat(c.isIncludeClosed()).isFalse();
    assertThat(c.getKeyword()).isNull();
    assertThat(c.getAgency()).isNull();
    assertThat(c.getMinPrice()).isNull();
    assertThat(c.getMaxPrice()).isNull();
    assertThat(c.getCloseFrom()).isNull();
    assertThat(c.getCloseTo()).isNull();
  }

  // ── 케이스 1 ──

  @Test
  void 헤더와_파라미터_없이_호출하면_200_공통_응답이고_서비스에_기본값이_간다() throws Exception {
    응답_준비();

    호출().andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.error").value(nullValue()));

    기본값이다(넘어간_조건());
  }

  @Test
  void 빈_값으로_주면_기본값이_서비스에_간다() throws Exception {
    응답_준비();

    호출("page", "", "size", "", "sort", "", "includeClosed", "").andExpect(status().isOk());

    기본값이다(넘어간_조건());
  }

  // ── 케이스 2 ──

  static Stream<Arguments> 틀린_요청() {
    String 백한자 = "가".repeat(101);
    return Stream.of(
        Arguments.of((Object) new String[] {"page", "0"}),
        Arguments.of((Object) new String[] {"page", "abc"}),
        Arguments.of((Object) new String[] {"size", "0"}),
        Arguments.of((Object) new String[] {"size", "101"}),
        Arguments.of((Object) new String[] {"sort", "foo"}),
        Arguments.of((Object) new String[] {"sort", "Latest"}),
        Arguments.of((Object) new String[] {"minPrice", "-1"}),
        Arguments.of((Object) new String[] {"minPrice", "abc"}),
        Arguments.of((Object) new String[] {"maxPrice", "-1"}),
        Arguments.of((Object) new String[] {"minPrice", "5", "maxPrice", "4"}),
        Arguments.of((Object) new String[] {"closeFrom", "2026-13-40"}),
        Arguments.of((Object) new String[] {"closeFrom", "2026-12-03T00:00"}),
        Arguments.of((Object) new String[] {"closeFrom", "12-05", "closeTo", "12-04"}),
        Arguments.of((Object) new String[] {"includeClosed", "maybe"}),
        Arguments.of((Object) new String[] {"keyword", 백한자}),
        Arguments.of((Object) new String[] {"agency", 백한자}));
  }

  @ParameterizedTest
  @MethodSource("틀린_요청")
  void 틀린_파라미터는_400_INVALID_INPUT이고_서비스를_안_부른다(String[] 이름_값) throws Exception {
    호출(이름_값)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));

    verifyNoInteractions(preSpecSearchService);
  }

  // ── 케이스 3 ──

  @ParameterizedTest
  @ValueSource(ints = {1, 100})
  void size_경계값은_200이다(int size) throws Exception {
    응답_준비();

    호출("size", String.valueOf(size)).andExpect(status().isOk());

    assertThat(넘어간_조건().getSize()).isEqualTo(size);
  }

  @Test
  void 키워드_100자는_200이다() throws Exception {
    응답_준비();

    호출("keyword", "가".repeat(100)).andExpect(status().isOk());

    verify(preSpecSearchService).search(any());
  }

  // ── 케이스 4 ──

  @Test
  void 받지_않는_파라미터를_보내도_200이고_조건이_파라미터_없을_때와_같다() throws Exception {
    응답_준비();

    호출("category", "SW", "negotiation", "true", "agencyCode", "X").andExpect(status().isOk());

    assertThat(넘어간_조건()).usingRecursiveComparison().isEqualTo(new PreSpecSearchCondition());
  }

  @Test
  void category가_101자여도_200이고_조건이_파라미터_없을_때와_같다() throws Exception {
    응답_준비();

    호출("category", "가".repeat(101)).andExpect(status().isOk());

    assertThat(넘어간_조건()).usingRecursiveComparison().isEqualTo(new PreSpecSearchCondition());
  }

  // ── 케이스 5 ──

  @ParameterizedTest
  @CsvSource({"latest,LATEST", "closeAt,CLOSE_AT", "price,PRICE"})
  void sort_글자가_정렬_기준으로_넘어간다(String 글자, BidSort 기대) throws Exception {
    응답_준비();

    호출("sort", 글자).andExpect(status().isOk());

    assertThat(넘어간_조건().getSort()).isEqualTo(기대);
  }

  // ── 케이스 6 ──

  private void 한_줄_준비(PreSpecSummary 카드) {
    given(preSpecSearchService.search(any()))
        .willReturn(
            new PreSpecSearchResponse(List.of(카드), 2, 10, 25, LocalDateTime.of(2026, 12, 3, 9, 0)));
  }

  private static PreSpecSummary 일부_null_카드() {
    return new PreSpecSummary("R26BD00000001", "제목", "기관", null, null, null, null, false);
  }

  @Test
  void 한_줄의_키가_정확히_여덟_개다() throws Exception {
    한_줄_준비(일부_null_카드());

    호출().andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items[0].length()").value(8))
        .andExpect(jsonPath("$.data.items[0]").value(hasKey("preSpecNo")))
        .andExpect(jsonPath("$.data.items[0]").value(hasKey("title")))
        .andExpect(jsonPath("$.data.items[0]").value(hasKey("demandAgencyName")))
        .andExpect(jsonPath("$.data.items[0]").value(hasKey("budgetAmount")))
        .andExpect(jsonPath("$.data.items[0]").value(hasKey("opinionCloseAt")))
        .andExpect(jsonPath("$.data.items[0]").value(hasKey("registeredAt")))
        .andExpect(jsonPath("$.data.items[0]").value(hasKey("attachmentUrl")))
        .andExpect(jsonPath("$.data.items[0]").value(hasKey("watched")));
  }

  @Test
  void null_값도_키가_유지된다() throws Exception {
    한_줄_준비(일부_null_카드());

    호출().andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items[0].budgetAmount").value(nullValue()))
        .andExpect(jsonPath("$.data.items[0].opinionCloseAt").value(nullValue()))
        .andExpect(jsonPath("$.data.items[0].registeredAt").value(nullValue()))
        .andExpect(jsonPath("$.data.items[0].attachmentUrl").value(nullValue()));
  }

  @Test
  void 날짜는_KST_오프셋으로_나가고_바깥_모양이_그대로다() throws Exception {
    한_줄_준비(
        new PreSpecSummary(
            "R26BD00000002",
            "제목",
            "기관",
            1_000_000L,
            LocalDateTime.of(2026, 12, 10, 17, 0),
            LocalDateTime.of(2026, 12, 1, 9, 30),
            "https://example.com/a.hwp",
            false));

    호출().andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items[0].opinionCloseAt").value("2026-12-10T17:00:00+09:00"))
        .andExpect(jsonPath("$.data.items[0].registeredAt").value("2026-12-01T09:30:00+09:00"))
        .andExpect(jsonPath("$.data.page").value(2))
        .andExpect(jsonPath("$.data.size").value(10))
        .andExpect(jsonPath("$.data.totalCount").value(25))
        .andExpect(jsonPath("$.data.collectedAt").value("2026-12-03T09:00:00+09:00"));
  }

  // ── 케이스 7 ──

  @Test
  void 서비스가_예외를_던지면_500_INTERNAL_ERROR이다() throws Exception {
    given(preSpecSearchService.search(any())).willThrow(new RuntimeException("boom"));

    호출().andExpect(status().isInternalServerError())
        .andExpect(jsonPath("$.error.code").value("INTERNAL_ERROR"));
  }
}
