package com.ssafy.bidalarm.agency.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import com.ssafy.bidalarm.global.client.G2bApiException;
import com.ssafy.bidalarm.global.client.G2bAwardClient;
import com.ssafy.bidalarm.global.client.G2bCallException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * FR-REVIEW-04.5 참가 확인. H2 + 고정 시계(KST 2026-12-05 10:00) + 가짜 조달청 Client. 케이스 번호는
 * docs/tdd/FR-REVIEW-04/FR-REVIEW-04.5.md 표.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
class ParticipationVerifyTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String BID = "R26BK01743600";
  private static final String OUR_NO = "3058157751";
  private static final String OTHER_NO = "1258123131";
  private static final String BODY = "{\"bidNo\":\"" + BID + "\"}";

  @TestConfiguration
  static class TestBeans {
    @Bean
    @Primary
    Clock fixedClock() {
      return Clock.fixed(Instant.parse("2026-12-05T01:00:00Z"), KST);
    }
  }

  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired JdbcTemplate jdbc;
  @Autowired AccessTokenProvider accessTokenProvider;
  @MockitoBean G2bAwardClient g2bAwardClient;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name, business_no) VALUES (10, '가나다건설', ?)", OUR_NO);
    jdbc.update("INSERT INTO company (id, name) VALUES (20, '라마바설비')");
    insertMember(1, 10, "owner@member.test", "홍길동", "ACTIVE");
    insertMember(4, 10, "gone@member.test", "김탈퇴", "INACTIVE");
    insertMember(2, 20, "other@member.test", "이무번호", "ACTIVE");
    jdbc.update("INSERT INTO agency (code, name) VALUES ('A1', '가기관')");
    jdbc.update("INSERT INTO agency (code, name) VALUES ('B1', '나기관')");
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM company_bid_participation");
    jdbc.update("DELETE FROM bid_notice");
    jdbc.update("DELETE FROM bid");
    jdbc.update("DELETE FROM agency_review");
    jdbc.update("DELETE FROM agency");
    jdbc.update("DELETE FROM refresh_token");
    jdbc.update("DELETE FROM member");
    jdbc.update("DELETE FROM company");
  }

  private void insertMember(long id, long companyId, String email, String name, String status) {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (?, ?, ?, 'x', ?, 'OWNER', ?)",
        id,
        companyId,
        email,
        name,
        status);
  }

  private void insertNotice(
      String bidNo, String ord, String status, String agencyCode, String openAt) {
    jdbc.update("MERGE INTO bid (bid_no) KEY (bid_no) VALUES (?)", bidNo);
    jdbc.update(
        "INSERT INTO bid_notice (bid_no, bid_ord, status, title, open_at, demand_agency_code,"
            + " raw_json, collected_at)"
            + " VALUES (?, ?, ?, '공고 제목', ?, ?, '{}', '2026-12-04 10:00:00')",
        bidNo,
        ord,
        status,
        openAt,
        agencyCode);
  }

  /** 이 기관·개찰 끝난 정상 공고. */
  private void insertPickable(String bidNo) {
    insertNotice(bidNo, "000", "ACTIVE", "A1", "2026-12-01 10:00:00");
  }

  private void insertParticipation(long companyId, String bidNo) {
    jdbc.update(
        "INSERT INTO company_bid_participation (company_id, bid_no, agency_code, verified_at)"
            + " VALUES (?, ?, 'A1', '2026-12-04 10:00:00')",
        companyId,
        bidNo);
  }

  private int participationCount() {
    return jdbc.queryForObject("SELECT COUNT(*) FROM company_bid_participation", Integer.class);
  }

  private String access(long memberId, long companyId) {
    return accessTokenProvider.issue(memberId, companyId, "OWNER").token();
  }

  private ResultActions call(String agencyCode, String body, String token) throws Exception {
    var request =
        post("/api/agencies/{c}/participations", agencyCode)
            .contentType(MediaType.APPLICATION_JSON)
            .content(body);
    if (token != null) {
      request = request.header("Authorization", "Bearer " + token);
    }
    return mockMvc.perform(request);
  }

  private ResultActions callA1(String body) throws Exception {
    return call("A1", body, access(1, 10));
  }

  // 1
  @Test
  void 우리_번호가_투찰_목록에_있으면_true와_함께_최신_차수_기관으로_이력이_생기고_리뷰_participation이_채워진다() throws Exception {
    insertNotice(BID, "000", "ACTIVE", "B1", "2026-12-01 10:00:00");
    insertNotice(BID, "001", "ACTIVE", "A1", "2026-12-01 10:00:00");
    when(g2bAwardClient.fetchBidderBiznos(BID)).thenReturn(List.of(OTHER_NO, OUR_NO));
    long agencyId = jdbc.queryForObject("SELECT id FROM agency WHERE code='A1'", Long.class);
    jdbc.update(
        "INSERT INTO agency_review (id, agency_id, member_id, rating_change, rating_payment,"
            + " rating_communication, content, created_at, updated_at)"
            + " VALUES (101, ?, 1, 3, 3, 3, '글', '2026-12-01 09:00:00', '2026-12-01 09:00:00')",
        agencyId);

    callA1(BODY).andExpect(status().isOk()).andExpect(jsonPath("$.data.verified").value(true));

    assertThat(participationCount()).isEqualTo(1);
    assertThat(
            jdbc.queryForObject(
                "SELECT agency_code FROM company_bid_participation WHERE company_id=10 AND bid_no=?",
                String.class,
                BID))
        .isEqualTo("A1");
    JsonNode reviews =
        objectMapper.readTree(
            mockMvc
                .perform(get("/api/agencies/A1/reviews"))
                .andReturn()
                .getResponse()
                .getContentAsString());
    assertThat(
            reviews.path("data").path("items").get(0).path("participation").path("bidNo").asText())
        .isEqualTo(BID);
  }

  // 2
  @Test
  void 우리_번호가_투찰_목록에_없으면_false이고_이력이_없다() throws Exception {
    insertPickable(BID);
    when(g2bAwardClient.fetchBidderBiznos(BID)).thenReturn(List.of(OTHER_NO));

    callA1(BODY).andExpect(status().isOk()).andExpect(jsonPath("$.data.verified").value(false));

    verify(g2bAwardClient).fetchBidderBiznos(BID);
    assertThat(participationCount()).isZero();
  }

  // 3
  @Test
  void 개찰결과가_빈_목록이면_false이고_다른_공고_기존_이력은_그대로다() throws Exception {
    insertPickable(BID);
    insertPickable("20261201-001");
    insertParticipation(10, "20261201-001");
    when(g2bAwardClient.fetchBidderBiznos(BID)).thenReturn(List.of());

    callA1(BODY).andExpect(status().isOk()).andExpect(jsonPath("$.data.verified").value(false));

    verify(g2bAwardClient).fetchBidderBiznos(BID);
    assertThat(participationCount()).isEqualTo(1);
  }

  // 4
  @Test
  void 이미_확인한_공고는_Client를_부르지_않고_true다() throws Exception {
    insertPickable(BID);
    insertParticipation(10, BID);

    callA1(BODY).andExpect(status().isOk()).andExpect(jsonPath("$.data.verified").value(true));

    verifyNoInteractions(g2bAwardClient);
  }

  // 5
  @Test
  void 회사에_사업자번호가_없으면_409_BUSINESS_NO_REQUIRED이고_Client를_부르지_않는다() throws Exception {
    insertPickable(BID);

    call("A1", BODY, access(2, 20))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error.code").value("BUSINESS_NO_REQUIRED"))
        .andExpect(jsonPath("$.error.message").value("회사 프로필에 사업자번호를 넣어 주세요"));

    verifyNoInteractions(g2bAwardClient);
  }

  private void assertNotPickable() throws Exception {
    callA1(BODY)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"))
        .andExpect(jsonPath("$.error.message").value("참가를 확인할 수 없는 공고예요"));
    verifyNoInteractions(g2bAwardClient);
  }

  // 6
  @Test
  void 다른_기관_공고면_400이고_Client를_부르지_않는다() throws Exception {
    insertNotice(BID, "000", "ACTIVE", "B1", "2026-12-01 10:00:00");

    assertNotPickable();
  }

  // 6
  @Test
  void 개찰_시각이_지금_1초_뒤인_공고면_400이다() throws Exception {
    insertNotice(BID, "000", "ACTIVE", "A1", "2026-12-05 10:00:01");

    assertNotPickable();
  }

  // 6
  @Test
  void 최신_차수가_취소공고면_400이다() throws Exception {
    insertPickable(BID);
    insertNotice(BID, "001", "CANCELED", "A1", "2026-12-01 10:00:00");

    assertNotPickable();
  }

  // 6
  @Test
  void 없는_공고번호면_400이다() throws Exception {
    assertNotPickable();
  }

  // 7
  @ParameterizedTest
  @ValueSource(
      strings = {
        "{}",
        "{\"bidNo\":null}",
        "{\"bidNo\":\"\"}",
        "{\"bidNo\":\"  \"}",
        "{\"bidNo\":\"123456789012345678901\"}",
        "{\"bidNo\":\" R26BK01743600 \"}",
        "{\"bidNo\":"
      })
  void bidNo_형식이_틀리면_400이고_Client를_부르지_않는다(String body) throws Exception {
    insertPickable(BID);

    callA1(body)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));

    verifyNoInteractions(g2bAwardClient);
  }

  // 8
  @Test
  void Client가_G2bCallException이면_503_G2B_UNAVAILABLE이고_이력이_없다() throws Exception {
    insertPickable(BID);
    when(g2bAwardClient.fetchBidderBiznos(anyString()))
        .thenThrow(new G2bCallException("호출 실패", null));

    callA1(BODY)
        .andExpect(status().isServiceUnavailable())
        .andExpect(jsonPath("$.error.code").value("G2B_UNAVAILABLE"))
        .andExpect(jsonPath("$.error.message").value("조달청에 연결하지 못했어요. 잠시 후 다시 시도해 주세요"));

    assertThat(participationCount()).isZero();
  }

  // 8
  @Test
  void Client가_G2bApiException이면_503_G2B_UNAVAILABLE이고_이력이_없다() throws Exception {
    insertPickable(BID);
    when(g2bAwardClient.fetchBidderBiznos(anyString())).thenThrow(new G2bApiException("99", "오류"));

    callA1(BODY)
        .andExpect(status().isServiceUnavailable())
        .andExpect(jsonPath("$.error.code").value("G2B_UNAVAILABLE"));

    assertThat(participationCount()).isZero();
  }

  // 9
  @Test
  void 없는_기관이면_번호가_없어도_404가_먼저다() throws Exception {
    call("ZZ", BODY, access(2, 20))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error.code").value("AGENCY_NOT_FOUND"));
  }

  // 9
  @Test
  void 잘못된_공고이면_번호가_없어도_400이_409보다_먼저다() throws Exception {
    call("A1", BODY, access(2, 20))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }

  // 10
  @Test
  void Access가_없으면_401이다() throws Exception {
    call("A1", BODY, null)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
  }

  // 10
  @Test
  void 탈퇴한_회원의_남은_Access는_401이다() throws Exception {
    call("A1", BODY, access(4, 10))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
  }

  // 11
  @Test
  void 같은_공고를_동시에_두_번_확인해도_둘_다_true이고_이력은_1건이다() throws Exception {
    insertPickable(BID);
    CountDownLatch both = new CountDownLatch(2);
    when(g2bAwardClient.fetchBidderBiznos(BID))
        .thenAnswer(
            inv -> {
              both.countDown();
              both.await(3, TimeUnit.SECONDS);
              return List.of(OUR_NO);
            });
    String token = access(1, 10);
    ExecutorService pool = Executors.newFixedThreadPool(2);
    try {
      List<Future<String>> futures = new ArrayList<>();
      for (int i = 0; i < 2; i++) {
        futures.add(
            pool.submit(
                () -> {
                  var r = call("A1", BODY, token).andReturn().getResponse();
                  return r.getStatus() + ":" + r.getContentAsString();
                }));
      }

      for (Future<String> f : futures) {
        String result = f.get(15, TimeUnit.SECONDS);
        assertThat(result).startsWith("200:");
        assertThat(
                objectMapper
                    .readTree(result.substring(4))
                    .path("data")
                    .path("verified")
                    .asBoolean())
            .isTrue();
      }
    } finally {
      pool.shutdownNow();
    }
    assertThat(participationCount()).isEqualTo(1);
  }

  // 12
  @Test
  void 응답과_로그에_사업자번호가_없다(CapturedOutput output) throws Exception {
    insertPickable(BID);
    when(g2bAwardClient.fetchBidderBiznos(BID)).thenReturn(List.of(OTHER_NO, OUR_NO));

    String body =
        callA1(BODY)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.verified").value(true))
            .andReturn()
            .getResponse()
            .getContentAsString();

    assertThat(body).doesNotContain(OUR_NO).doesNotContain(OTHER_NO);
    assertThat(output.getAll()).doesNotContain(OUR_NO).doesNotContain(OTHER_NO);
  }

  // BUG-1820
  @Test
  void 참가_확인_중_조달청이_코드_22로_실패하면_로그에_공고번호와_코드가_남고_사업자번호는_없다(CapturedOutput output) throws Exception {
    insertPickable(BID);
    when(g2bAwardClient.fetchBidderBiznos(BID)).thenThrow(new G2bApiException("22", "한도 초과"));

    callA1(BODY)
        .andExpect(status().isServiceUnavailable())
        .andExpect(jsonPath("$.error.code").value("G2B_UNAVAILABLE"));

    assertThat(output.getAll().lines().filter(l -> l.contains("WARN") && l.contains(BID)))
        .anySatisfy(l -> assertThat(l.substring(l.indexOf(BID) + BID.length())).contains("22"));
    assertThat(output.getAll()).doesNotContain(OUR_NO);
  }
}
