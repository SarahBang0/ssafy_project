package com.ssafy.bidalarm.bid.controller;

import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.domain.BidSummaryRow;
import com.ssafy.bidalarm.bid.mapper.BidNoticeMapper;
import com.ssafy.bidalarm.bid.mapper.BidSummaryMapper;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

/** FR-AI-02.5 GET /api/bids/{bidNo}/summary. 비로그인으로, 매퍼만 목으로 둔다. */
@SpringBootTest
@AutoConfigureMockMvc
class BidSummaryControllerTest {

  private static final String NO = "R26BK01736987";
  private static final String URL = "/api/bids/" + NO + "/summary";

  @Autowired MockMvc mockMvc;

  @MockitoBean BidNoticeMapper noticeMapper;
  @MockitoBean BidSummaryMapper summaryMapper;

  private void givenNotice() {
    BidNotice n = new BidNotice();
    ReflectionTestUtils.setField(n, "bidNo", NO);
    ReflectionTestUtils.setField(n, "bidOrd", "001");
    given(noticeMapper.findLatestByBidNo(NO)).willReturn(Optional.of(n));
  }

  // 케이스 5
  @Test
  void 비로그인으로_요약이_있는_공고를_부르면_200과_3줄이_나간다() throws Exception {
    givenNotice();
    given(summaryMapper.find(NO, "001"))
        .willReturn(
            Optional.of(
                new BidSummaryRow(
                    NO,
                    "001",
                    "[\"첫째 줄\",\"둘째 줄\",\"셋째 줄\"]",
                    LocalDateTime.of(2026, 12, 8, 12, 0))));

    mockMvc
        .perform(get(URL))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.summary.lines", hasSize(3)));
  }

  // 케이스 6
  @Test
  void 요약이_없으면_200이고_summary_키는_남고_값은_null이다() throws Exception {
    givenNotice();
    given(summaryMapper.find(NO, "001")).willReturn(Optional.empty());

    mockMvc
        .perform(get(URL))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data").value(hasKey("summary")))
        .andExpect(jsonPath("$.data.summary").value(nullValue()));
  }

  // 케이스 7
  @Test
  void 경로가_소문자와_앞뒤_공백이어도_대문자_공고번호로_찾아_200이다() throws Exception {
    givenNotice();
    given(summaryMapper.find(NO, "001")).willReturn(Optional.empty());

    mockMvc
        .perform(get("/api/bids/{bidNo}/summary", " r26bk01736987 "))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.bidNoticeNo").value(NO));
  }

  // 케이스 8
  @Test
  void 없는_공고번호면_404_BID_NOT_FOUND이다() throws Exception {
    given(noticeMapper.findLatestByBidNo(NO)).willReturn(Optional.empty());

    mockMvc
        .perform(get(URL))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error.code").value("BID_NOT_FOUND"));
  }
}
