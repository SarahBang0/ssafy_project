package com.ssafy.bidalarm.bid.controller;

import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.domain.BidStatus;
import com.ssafy.bidalarm.bid.domain.BidSummaryRow;
import com.ssafy.bidalarm.bid.mapper.BidNoticeMapper;
import com.ssafy.bidalarm.bid.mapper.BidSummaryMapper;
import com.ssafy.bidalarm.bid.service.BidSummaryOnOpenQueue;
import com.ssafy.bidalarm.bid.service.BidSummaryOnOpenQueue.SubmitResult;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

/** FR-AI-02.7 POST /api/bids/{bidNo}/summary. 비로그인으로, 매퍼·대기열은 목, 시계는 고정(KST). */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = "ai.summary.enabled=true")
@Import(BidSummaryCreateControllerTest.FixedClockConfig.class)
class BidSummaryCreateControllerTest {

  private static final String NO = "R26BK01736987";
  private static final String URL = "/api/bids/" + NO + "/summary";
  private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 11, 10, 0);

  @TestConfiguration
  static class FixedClockConfig {
    @Bean
    @Primary
    Clock fixedClock() {
      return Clock.fixed(Instant.parse("2026-12-11T01:00:00Z"), ZoneId.of("Asia/Seoul"));
    }
  }

  @Autowired MockMvc mockMvc;

  @MockitoBean BidNoticeMapper noticeMapper;
  @MockitoBean BidSummaryMapper summaryMapper;
  @MockitoBean BidSummaryOnOpenQueue queue;

  private BidNotice givenNotice(BidStatus status, LocalDateTime closeAt, LocalDateTime openAt) {
    BidNotice n = new BidNotice();
    ReflectionTestUtils.setField(n, "bidNo", NO);
    ReflectionTestUtils.setField(n, "bidOrd", "001");
    ReflectionTestUtils.setField(n, "status", status);
    ReflectionTestUtils.setField(n, "closeAt", closeAt);
    ReflectionTestUtils.setField(n, "openAt", openAt);
    given(noticeMapper.findLatestByBidNo(NO)).willReturn(Optional.of(n));
    given(summaryMapper.find(NO, "001")).willReturn(Optional.empty());
    given(queue.submit(any())).willReturn(SubmitResult.ACCEPTED);
    return n;
  }

  // 케이스 1
  @Test
  void 마감_전이고_요약이_없으면_202와_null이고_최신_차수로_대기열에_한_번_넣는다() throws Exception {
    givenNotice(BidStatus.ACTIVE, NOW.plusDays(3), null);

    mockMvc
        .perform(post(URL))
        .andExpect(status().isAccepted())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data").value(hasKey("summary")))
        .andExpect(jsonPath("$.data.summary").value(nullValue()))
        .andExpect(jsonPath("$.data.bidNoticeNo").value(NO))
        .andExpect(jsonPath("$.data.bidNoticeOrd").value("001"));
    verify(queue, times(1))
        .submit(argThat(n -> NO.equals(n.getBidNo()) && "001".equals(n.getBidOrd())));
  }

  // 케이스 2
  @Test
  void 최신_차수_요약이_저장돼_있으면_200과_3줄이고_대기열은_안_부른다() throws Exception {
    givenNotice(BidStatus.ACTIVE, NOW.plusDays(3), null);
    given(summaryMapper.find(NO, "001"))
        .willReturn(
            Optional.of(
                new BidSummaryRow(
                    NO,
                    "001",
                    "[\"첫째 줄\",\"둘째 줄\",\"셋째 줄\"]",
                    LocalDateTime.of(2026, 12, 8, 12, 0))));

    mockMvc
        .perform(post(URL))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.summary.lines", hasSize(3)));
    verify(queue, never()).submit(any());
  }

  // 케이스 3
  @Test
  void 최신_차수가_취소공고면_409_SUMMARY_NOT_AVAILABLE이고_대기열은_안_부른다() throws Exception {
    givenNotice(BidStatus.CANCELED, NOW.plusDays(3), null);

    mockMvc
        .perform(post(URL))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error.code").value("SUMMARY_NOT_AVAILABLE"));
    verify(queue, never()).submit(any());
  }

  // 케이스 4
  @Test
  void 마감이_정확히_지금이면_409이다() throws Exception {
    givenNotice(BidStatus.ACTIVE, NOW, null);

    mockMvc
        .perform(post(URL))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error.code").value("SUMMARY_NOT_AVAILABLE"));
    verify(queue, never()).submit(any());
  }

  // 케이스 5
  @Test
  void 마감이_지금보다_1분_뒤면_202이다() throws Exception {
    givenNotice(BidStatus.ACTIVE, NOW.plusMinutes(1), null);

    mockMvc.perform(post(URL)).andExpect(status().isAccepted());
    verify(queue, times(1)).submit(any());
  }

  // 케이스 6 (리뷰 #1483: 마감이 없으면 개찰 시각으로 본다)
  @Test
  void 마감일이_없고_개찰이_지금보다_뒤면_202이다() throws Exception {
    givenNotice(BidStatus.ACTIVE, null, NOW.plusHours(1));

    mockMvc.perform(post(URL)).andExpect(status().isAccepted());
    verify(queue, times(1)).submit(any());
  }

  // 케이스 6
  static Object[][] 마감_기준이_없는_경우() {
    return new Object[][] {
      {"마감 없음 + 개찰 지남", null, NOW.minusDays(1)},
      {"마감·개찰 모두 없음", null, null}
    };
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("마감_기준이_없는_경우")
  void 마감일이_없고_개찰도_지났거나_없으면_409이다(String 상황, LocalDateTime closeAt, LocalDateTime openAt)
      throws Exception {
    givenNotice(BidStatus.ACTIVE, closeAt, openAt);

    mockMvc
        .perform(post(URL))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error.code").value("SUMMARY_NOT_AVAILABLE"));
    verify(queue, never()).submit(any());
  }

  // 케이스 7
  @Test
  void 대기열이_가득_차면_429_TOO_MANY_REQUESTS이다() throws Exception {
    givenNotice(BidStatus.ACTIVE, NOW.plusDays(3), null);
    given(queue.submit(any())).willReturn(SubmitResult.FULL);

    mockMvc
        .perform(post(URL))
        .andExpect(status().isTooManyRequests())
        .andExpect(jsonPath("$.error.code").value("TOO_MANY_REQUESTS"));
  }

  // 케이스 9
  static Object[][] 잘못된_공고번호() {
    return new Object[][] {
      {"없는 공고", "R26BK00000000", 404, "BID_NOT_FOUND"},
      {"21자 번호", "R26BK0173698712345678", 400, "INVALID_INPUT"}
    };
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("잘못된_공고번호")
  void 없는_공고는_404_너무_긴_번호는_400이고_대기열은_안_부른다(String 상황, String bidNo, int http, String code)
      throws Exception {
    given(noticeMapper.findLatestByBidNo(bidNo)).willReturn(Optional.empty());

    mockMvc
        .perform(post("/api/bids/{bidNo}/summary", bidNo))
        .andExpect(status().is(http))
        .andExpect(jsonPath("$.error.code").value(code));
    verify(queue, never()).submit(any());
  }

  // 케이스 10
  @Test
  void 앞_차수에만_요약이_있고_최신_차수에_없으면_202이다() throws Exception {
    givenNotice(BidStatus.ACTIVE, NOW.plusDays(3), null);
    given(summaryMapper.find(NO, "000"))
        .willReturn(
            Optional.of(
                new BidSummaryRow(
                    NO, "000", "[\"가\",\"나\",\"다\"]", LocalDateTime.of(2026, 12, 8, 12, 0))));

    mockMvc
        .perform(post(URL))
        .andExpect(status().isAccepted())
        .andExpect(jsonPath("$.data.summary").value(nullValue()));
    verify(queue, times(1)).submit(any());
  }
}
