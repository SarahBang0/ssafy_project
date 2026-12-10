package com.ssafy.bidalarm.bid.controller;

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

import com.ssafy.bidalarm.bid.dto.BidSearchResponse;
import com.ssafy.bidalarm.bid.dto.BidSummary;
import com.ssafy.bidalarm.bid.service.BidSearchCondition;
import com.ssafy.bidalarm.bid.service.BidSearchService;
import com.ssafy.bidalarm.bid.service.BidSort;
import com.ssafy.bidalarm.global.config.JacksonConfig;
import com.ssafy.bidalarm.global.exception.GlobalExceptionHandler;
import com.ssafy.bidalarm.watch.mapper.WatchMapper;
import com.ssafy.bidalarm.watch.service.WatchedBidMarker;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** FR-BID-02.7 GET /api/bids. */
@WebMvcTest(BidSearchController.class)
@Import({GlobalExceptionHandler.class, JacksonConfig.class, WatchedBidMarker.class})
class BidSearchControllerTest {

  @Autowired MockMvc mockMvc;

  @MockitoBean BidSearchService bidSearchService;
  @MockitoBean WatchMapper watchMapper;

  private static BidSearchResponse 빈_응답() {
    return new BidSearchResponse(List.of(), 1, 20, 0, null);
  }

  private BidSearchCondition 넘어간_조건() {
    ArgumentCaptor<BidSearchCondition> captor = ArgumentCaptor.forClass(BidSearchCondition.class);
    verify(bidSearchService).search(captor.capture());
    return captor.getValue();
  }

  private ResultActions 호출(String... 이름_값) throws Exception {
    var req = get("/api/bids");
    for (int i = 0; i < 이름_값.length; i += 2) {
      req = req.param(이름_값[i], 이름_값[i + 1]);
    }
    return mockMvc.perform(req);
  }

  private void 응답_준비() {
    given(bidSearchService.search(any())).willReturn(빈_응답());
  }

  @Test
  void 파라미터_없이_호출하면_200이고_서비스에_기본값이_간다() throws Exception {
    응답_준비();

    호출().andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true));

    BidSearchCondition c = 넘어간_조건();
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
    assertThat(c.getCategory()).isNull();
    assertThat(c.getNegotiation()).isNotEqualTo(Boolean.TRUE);
  }

  @Test
  void 모든_파라미터를_주면_조건_객체에_값이_그대로_간다() throws Exception {
    응답_준비();

    호출(
            "keyword", "시스템",
            "agency", "서울",
            "minPrice", "100",
            "maxPrice", "200",
            "closeFrom", "2026-12-01",
            "closeTo", "2026-12-31",
            "category", "SW 및 시스템 개발",
            "negotiation", "true",
            "includeClosed", "true",
            "sort", "price",
            "page", "3",
            "size", "50")
        .andExpect(status().isOk());

    BidSearchCondition c = 넘어간_조건();
    assertThat(c.getKeyword()).isEqualTo("시스템");
    assertThat(c.getAgency()).isEqualTo("서울");
    assertThat(c.getMinPrice()).isEqualTo(100L);
    assertThat(c.getMaxPrice()).isEqualTo(200L);
    assertThat(c.getCloseFrom()).isEqualTo(LocalDate.of(2026, 12, 1));
    assertThat(c.getCloseTo()).isEqualTo(LocalDate.of(2026, 12, 31));
    assertThat(c.getCategory()).isEqualTo("SW 및 시스템 개발");
    assertThat(c.getNegotiation()).isTrue();
    assertThat(c.isIncludeClosed()).isTrue();
    assertThat(c.getSort()).isEqualTo(BidSort.PRICE);
    assertThat(c.getPage()).isEqualTo(3);
    assertThat(c.getSize()).isEqualTo(50);
  }

  @Test
  void 빈_값으로_주면_기본값이고_조건_없음이다() throws Exception {
    응답_준비();

    호출(
            "page", "",
            "size", "",
            "sort", "",
            "includeClosed", "",
            "negotiation", "",
            "keyword", "",
            "minPrice", "",
            "closeFrom", "")
        .andExpect(status().isOk());

    BidSearchCondition c = 넘어간_조건();
    assertThat(c.getPage()).isEqualTo(1);
    assertThat(c.getSize()).isEqualTo(20);
    assertThat(c.getSort()).isEqualTo(BidSort.LATEST);
    assertThat(c.isIncludeClosed()).isFalse();
    assertThat(c.getNegotiation()).isNotEqualTo(Boolean.TRUE);
    assertThat(c.getMinPrice()).isNull();
    assertThat(c.getCloseFrom()).isNull();
  }

  @ParameterizedTest
  @CsvSource({"latest,LATEST", "closeAt,CLOSE_AT", "price,PRICE"})
  void sort_글자가_정렬_기준으로_바뀐다(String 글자, BidSort 기대) throws Exception {
    응답_준비();

    호출("sort", 글자).andExpect(status().isOk());

    assertThat(넘어간_조건().getSort()).isEqualTo(기대);
  }

  @ParameterizedTest
  @CsvSource({
    "page,0",
    "page,abc",
    "size,0",
    "size,101",
    "sort,foo",
    "sort,Latest",
    "minPrice,-1",
    "minPrice,abc",
    "maxPrice,-1",
    "closeFrom,2026-13-40",
    "closeFrom,2026-12-03T00:00",
    "includeClosed,maybe",
    "negotiation,maybe"
  })
  void 형식이_틀린_파라미터는_400_INVALID_INPUT이고_서비스를_안_부른다(String 이름, String 값) throws Exception {
    호출(이름, 값)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));

    verifyNoInteractions(bidSearchService);
  }

  @ParameterizedTest
  @CsvSource({
    "minPrice,200,maxPrice,100",
    "closeFrom,2026-12-05,closeTo,2026-12-03",
  })
  void 범위가_뒤집히면_400이고_서비스를_안_부른다(String a, String av, String b, String bv) throws Exception {
    호출(a, av, b, bv).andExpect(status().isBadRequest());

    verifyNoInteractions(bidSearchService);
  }

  @ParameterizedTest
  @CsvSource({
    "minPrice,100,maxPrice,100",
    "closeFrom,2026-12-03,closeTo,2026-12-03",
  })
  void 범위의_양끝이_같으면_200이다(String a, String av, String b, String bv) throws Exception {
    응답_준비();

    호출(a, av, b, bv).andExpect(status().isOk());

    verify(bidSearchService).search(any());
  }

  @ParameterizedTest
  @ValueSource(strings = {"keyword", "agency", "category"})
  void 글자_수가_101자면_400이고_서비스를_안_부른다(String 이름) throws Exception {
    호출(이름, "가".repeat(101)).andExpect(status().isBadRequest());

    verifyNoInteractions(bidSearchService);
  }

  @Test
  void 수요기관_코드가_21자면_400_INVALID_INPUT이고_서비스를_안_부른다() throws Exception {
    호출("agencyCode", "A".repeat(21))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));

    verifyNoInteractions(bidSearchService);
  }

  @ParameterizedTest
  @ValueSource(strings = {"keyword", "agency", "category"})
  void 공백이_앞뒤에_붙은_100자는_200이다(String 이름) throws Exception {
    응답_준비();

    호출(이름, " " + "가".repeat(100) + "　").andExpect(status().isOk());

    verify(bidSearchService).search(any());
  }

  @ParameterizedTest
  @ValueSource(ints = {1, 100})
  void size_경계값은_200이다(int size) throws Exception {
    응답_준비();

    호출("size", String.valueOf(size)).andExpect(status().isOk());

    assertThat(넘어간_조건().getSize()).isEqualTo(size);
  }

  @Test
  void 서비스_응답이_명세_모양과_KST_시각_null_키_유지로_나간다() throws Exception {
    BidSummary 빈카드 =
        new BidSummary("R26BK00000001", "000", "제목", "기관", null, null, null, null, false, false);
    BidSummary 찬카드 =
        new BidSummary(
            "R26BK00000002",
            "001",
            "도로 보수 공사",
            "서울특별시",
            1_000_000L,
            900_000L,
            LocalDateTime.of(2026, 12, 3, 17, 0),
            "일반공고",
            true,
            false);
    given(bidSearchService.search(any()))
        .willReturn(
            new BidSearchResponse(
                List.of(빈카드, 찬카드), 2, 10, 25, LocalDateTime.of(2026, 12, 3, 9, 0)));

    호출().andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items.length()").value(2))
        .andExpect(jsonPath("$.data.page").value(2))
        .andExpect(jsonPath("$.data.size").value(10))
        .andExpect(jsonPath("$.data.totalCount").value(25))
        .andExpect(jsonPath("$.data.collectedAt").value("2026-12-03T09:00:00+09:00"))
        .andExpect(jsonPath("$.data.items[0]").value(hasKey("estimatedPrice")))
        .andExpect(jsonPath("$.data.items[0].estimatedPrice").value(nullValue()))
        .andExpect(jsonPath("$.data.items[0]").value(hasKey("budgetAmount")))
        .andExpect(jsonPath("$.data.items[0].budgetAmount").value(nullValue()))
        .andExpect(jsonPath("$.data.items[0]").value(hasKey("closeAt")))
        .andExpect(jsonPath("$.data.items[0].closeAt").value(nullValue()))
        .andExpect(jsonPath("$.data.items[0]").value(hasKey("noticeKind")))
        .andExpect(jsonPath("$.data.items[0].noticeKind").value(nullValue()))
        .andExpect(jsonPath("$.data.items[0]").value(hasKey("isNegotiation")))
        .andExpect(jsonPath("$.data.items[0]").value(hasKey("watched")))
        .andExpect(jsonPath("$.data.items[0]").value(hasKey("bidNoticeNo")))
        .andExpect(jsonPath("$.data.items[0]").value(hasKey("bidNoticeOrd")))
        .andExpect(jsonPath("$.data.items[0]").value(hasKey("title")))
        .andExpect(jsonPath("$.data.items[0]").value(hasKey("demandAgencyName")))
        .andExpect(jsonPath("$.data.items[1].closeAt").value("2026-12-03T17:00:00+09:00"))
        .andExpect(jsonPath("$.data.items[1].isNegotiation").value(true));
  }

  @Test
  void 서비스가_예외를_던지면_500_INTERNAL_ERROR이다() throws Exception {
    given(bidSearchService.search(any())).willThrow(new RuntimeException("boom"));

    호출().andExpect(status().isInternalServerError())
        .andExpect(jsonPath("$.error.code").value("INTERNAL_ERROR"));
  }

  @Test
  void page가_int_최댓값이면_200이고_그대로_간다() throws Exception {
    응답_준비();

    호출("page", "2147483647").andExpect(status().isOk());

    assertThat(넘어간_조건().getPage()).isEqualTo(Integer.MAX_VALUE);
  }

  @Test
  void page가_int_범위를_넘으면_400이고_서비스를_안_부른다() throws Exception {
    호출("page", "2147483648").andExpect(status().isBadRequest());

    verifyNoInteractions(bidSearchService);
  }
}
