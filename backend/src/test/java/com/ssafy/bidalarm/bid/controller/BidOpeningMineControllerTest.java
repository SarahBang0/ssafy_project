package com.ssafy.bidalarm.bid.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.domain.BidStatus;
import com.ssafy.bidalarm.bid.mapper.BidNoticeMapper;
import com.ssafy.bidalarm.company.mapper.CompanyProfileMapper;
import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import com.ssafy.bidalarm.global.client.G2bAwardClient;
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

/**
 * FR-BID-07.5 GET /api/bids/{bidNo}/opening-result 「우리 회사」 (선택 인증). 저장은 H2 실물, 시계 고정. 회사 번호는
 * CompanyProfileMapper 목(회사 행 만들기에 필요한 칸이 많아 번호 한 값만 주려고).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(BidOpeningMineControllerTest.FixedClockConfig.class)
class BidOpeningMineControllerTest {

  private static final String NO = "R26BK01743600";
  private static final String URL = "/api/bids/" + NO + "/opening-result";
  private static final long COMPANY_ID = 10L;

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
  @Autowired AccessTokenProvider accessTokenProvider;

  @MockitoBean BidNoticeMapper noticeMapper;
  @MockitoBean G2bAwardClient g2bAwardClient;
  @MockitoBean CompanyProfileMapper companyProfileMapper;

  @BeforeEach
  void setUp() {
    clean();
    BidNotice n = new BidNotice();
    ReflectionTestUtils.setField(n, "bidNo", NO);
    ReflectionTestUtils.setField(n, "bidOrd", "000");
    ReflectionTestUtils.setField(n, "status", BidStatus.ACTIVE);
    ReflectionTestUtils.setField(n, "openAt", LocalDateTime.of(2026, 12, 14, 10, 0, 0));
    given(noticeMapper.findLatestByBidNo(NO)).willReturn(Optional.of(n));
    given(g2bAwardClient.fetchOpeningRows(NO))
        .willReturn(
            List.of(
                g("1", "동우바이오(주)", "3058157751", "154100", "88.201", "정상"),
                g("2", "(주)그린월드", "1258123131", "154347", "88.342", "정상"),
                g("3", "주식회사 삼미환경", "1268158308", "154500", "88.43", "정상")));
    given(companyProfileMapper.findBusinessNo(COMPANY_ID)).willReturn("1268158308");
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM bid_opening_row");
    jdbc.update("DELETE FROM bid_opening_result");
  }

  private static G2bOpeningRow g(
      String rank, String name, String bizNo, String amt, String rate, String remark) {
    return new G2bOpeningRow(rank, name, bizNo, amt, rate, remark, "000", "000");
  }

  // 케이스 8
  @Test
  void 유효한_Access로_부르면_회사_번호와_같은_줄만_mine이_true이고_사업자번호는_본문에_없다() throws Exception {
    String token = accessTokenProvider.issue(999L, COMPANY_ID, "USER").token();

    String body =
        mockMvc
            .perform(get(URL).header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.rows[0].mine").value(false))
            .andExpect(jsonPath("$.data.rows[1].mine").value(false))
            .andExpect(jsonPath("$.data.rows[2].mine").value(true))
            .andExpect(jsonPath("$.data.firstPlace.mine").value(false))
            .andReturn()
            .getResponse()
            .getContentAsString();

    assertThat(body)
        .doesNotContain("businessNo")
        .doesNotContain("3058157751")
        .doesNotContain("1258123131")
        .doesNotContain("1268158308");
  }

  // 케이스 9
  @Test
  void 잘못된_Access면_401이다() throws Exception {
    mockMvc
        .perform(get(URL).header("Authorization", "Bearer abc"))
        .andExpect(status().isUnauthorized());
  }

  // 케이스 9
  @Test
  void 토큰이_없으면_200이고_모두_mine이_false다() throws Exception {
    mockMvc
        .perform(get(URL))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.rows[2].mine").value(false))
        .andExpect(jsonPath("$.data.firstPlace.mine").value(false));
  }
}
