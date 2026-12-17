package com.ssafy.bidalarm.bid.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasKey;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.domain.BidStatus;
import com.ssafy.bidalarm.bid.mapper.BidNoticeMapper;
import com.ssafy.bidalarm.global.client.G2bAwardClient;
import com.ssafy.bidalarm.global.client.G2bCallException;
import com.ssafy.bidalarm.global.client.G2bOpeningRow;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

/** FR-BID-07.4 GET /api/bids/{bidNo}/opening-result. 비로그인, 저장은 H2 실물, 시계 고정. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(BidOpeningControllerTest.FixedClockConfig.class)
class BidOpeningControllerTest {

  private static final String NO = "R26BK01743600";
  private static final String URL = "/api/bids/" + NO + "/opening-result";

  @TestConfiguration
  static class FixedClockConfig {
    @Bean
    @Primary
    Clock fixedClock() {
      return Clock.fixed(Instant.parse("2026-12-14T02:20:00Z"), ZoneId.of("Asia/Seoul"));
    }
  }

  @Autowired MockMvc mockMvc;
  @Autowired JdbcTemplate jdbc;

  @MockitoBean BidNoticeMapper noticeMapper;
  @MockitoBean G2bAwardClient g2bAwardClient;

  @BeforeEach
  void setUp() {
    clean();
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM bid_opening_row");
    jdbc.update("DELETE FROM bid_opening_result");
  }

  private void givenOpenedNotice() {
    BidNotice n = new BidNotice();
    ReflectionTestUtils.setField(n, "bidNo", NO);
    ReflectionTestUtils.setField(n, "bidOrd", "000");
    ReflectionTestUtils.setField(n, "status", BidStatus.ACTIVE);
    ReflectionTestUtils.setField(n, "openAt", LocalDateTime.of(2026, 12, 14, 10, 0, 0));
    given(noticeMapper.findLatestByBidNo(NO)).willReturn(Optional.of(n));
  }

  private static G2bOpeningRow g(
      String rank, String name, String bizNo, String amt, String rate, String remark) {
    return new G2bOpeningRow(rank, name, bizNo, amt, rate, remark, "000", "000");
  }

  // 케이스 13
  @Test
  void 비로그인으로_개찰_끝난_공고를_부르면_200과_응답_칸_전부가_나가고_사업자번호와_대표자명은_없다() throws Exception {
    givenOpenedNotice();
    given(g2bAwardClient.fetchOpeningRows(NO))
        .willReturn(
            List.of(
                g("1", "동우바이오(주)", "3058157751", "154100", "88.201", "정상"),
                g("2", "(주)그린월드", "1258123131", "154347", "88.342", "정상"),
                g("", "주식회사 그린웨이", "3018129326", "153530", "87.874", "낙찰하한선 미달")));

    String body =
        mockMvc
            .perform(get(URL))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.success").value(true))
            .andExpect(jsonPath("$.data.bidNo").value(NO))
            .andExpect(jsonPath("$.data.status").value("OK"))
            .andExpect(jsonPath("$.data.fetchedAt").value("2026-12-14T11:20:00+09:00"))
            .andExpect(jsonPath("$.data.totalCount").value(3))
            .andExpect(jsonPath("$.data.firstPlace.companyName").value("동우바이오(주)"))
            .andExpect(jsonPath("$.data.firstPlace.bidAmount").value(154100))
            .andExpect(jsonPath("$.data.firstPlace.bidRate").value(88.201))
            .andExpect(jsonPath("$.data.firstPlace.mine").value(false))
            .andExpect(jsonPath("$.data.rows.length()").value(3))
            .andExpect(jsonPath("$.data.rows[0]").value(hasKey("rank")))
            .andExpect(jsonPath("$.data.rows[0]").value(hasKey("companyName")))
            .andExpect(jsonPath("$.data.rows[0]").value(hasKey("bidAmount")))
            .andExpect(jsonPath("$.data.rows[0]").value(hasKey("bidRate")))
            .andExpect(jsonPath("$.data.rows[0]").value(hasKey("remark")))
            .andExpect(jsonPath("$.data.rows[0].mine").value(false))
            .andReturn()
            .getResponse()
            .getContentAsString();

    assertThat(body)
        .doesNotContain("businessNo")
        .doesNotContain("3058157751")
        .doesNotContain("1258123131")
        .doesNotContain("3018129326")
        .doesNotContain("김용호");
  }

  // 케이스 14
  @Test
  void 없는_공고면_404_BID_NOT_FOUND이고_조달청을_부르지_않는다() throws Exception {
    given(noticeMapper.findLatestByBidNo(anyString())).willReturn(Optional.empty());

    mockMvc
        .perform(get(URL))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error.code").value("BID_NOT_FOUND"));

    verifyNoInteractions(g2bAwardClient);
  }

  // 케이스 14
  @Test
  void 공고번호가_21자면_400_INVALID_INPUT이고_조달청을_부르지_않는다() throws Exception {
    mockMvc
        .perform(get("/api/bids/{bidNo}/opening-result", "R26BK0174360012345678"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));

    verifyNoInteractions(g2bAwardClient);
  }

  // 케이스 14
  @Test
  void 조달청_호출이_실패하면_503_G2B_UNAVAILABLE이다() throws Exception {
    givenOpenedNotice();
    given(g2bAwardClient.fetchOpeningRows(NO)).willThrow(new G2bCallException("호출 실패", null));

    mockMvc
        .perform(get(URL))
        .andExpect(status().isServiceUnavailable())
        .andExpect(jsonPath("$.error.code").value("G2B_UNAVAILABLE"));
  }
}
