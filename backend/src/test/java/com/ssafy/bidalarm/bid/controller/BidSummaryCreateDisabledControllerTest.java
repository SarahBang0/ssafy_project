package com.ssafy.bidalarm.bid.controller;

import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.domain.BidStatus;
import com.ssafy.bidalarm.bid.mapper.BidNoticeMapper;
import com.ssafy.bidalarm.bid.mapper.BidSummaryMapper;
import com.ssafy.bidalarm.bid.service.BidSummaryOnOpenQueue;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

/** FR-AI-02.7 케이스 8. ai.summary.enabled=false(꺼짐)일 때의 POST /api/bids/{bidNo}/summary. */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = "ai.summary.enabled=false")
class BidSummaryCreateDisabledControllerTest {

  private static final String NO = "R26BK01736987";

  @Autowired MockMvc mockMvc;

  @MockitoBean BidNoticeMapper noticeMapper;
  @MockitoBean BidSummaryMapper summaryMapper;
  @MockitoBean BidSummaryOnOpenQueue queue;

  // 케이스 8
  @Test
  void 요약_기능이_꺼져_있으면_200과_null이고_대기열은_안_부른다() throws Exception {
    BidNotice n = new BidNotice();
    ReflectionTestUtils.setField(n, "bidNo", NO);
    ReflectionTestUtils.setField(n, "bidOrd", "001");
    ReflectionTestUtils.setField(n, "status", BidStatus.ACTIVE);
    ReflectionTestUtils.setField(n, "closeAt", LocalDateTime.now().plusDays(30));
    given(noticeMapper.findLatestByBidNo(NO)).willReturn(Optional.of(n));
    given(summaryMapper.find(NO, "001")).willReturn(Optional.empty());

    mockMvc
        .perform(post("/api/bids/" + NO + "/summary"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data").value(hasKey("summary")))
        .andExpect(jsonPath("$.data.summary").value(nullValue()));
    verify(queue, never()).submit(any());
  }
}
