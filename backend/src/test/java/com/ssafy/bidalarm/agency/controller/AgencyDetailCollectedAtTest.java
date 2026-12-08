package com.ssafy.bidalarm.agency.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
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
import org.springframework.test.web.servlet.MockMvc;

/** FR-REVIEW-01.9 GET /api/agencies/{code}의 collectedAt. 시계는 2026-12-08 13:00 KST 고정. H2. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(AgencyDetailCollectedAtTest.FixedClockConfig.class)
class AgencyDetailCollectedAtTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");

  @TestConfiguration
  static class FixedClockConfig {
    @Bean
    @Primary
    Clock fixedClock() {
      return Clock.fixed(Instant.parse("2026-12-08T04:00:00Z"), KST);
    }
  }

  @Autowired MockMvc mockMvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired ObjectMapper objectMapper;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO agency (code, name) VALUES ('RV19A1', '가기관')");
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM collect_log");
    jdbc.update("DELETE FROM agency_review");
    jdbc.update("DELETE FROM agency WHERE code = 'RV19A1'");
  }

  private void insertLog(String jobType, String status, String rangeEnd) {
    jdbc.update(
        "INSERT INTO collect_log (job_type, range_start, range_end, status, started_at)"
            + " VALUES (?, '2026-12-08 08:00:00', ?, ?, '2026-12-08 12:30:00')",
        jobType,
        rangeEnd,
        status);
  }

  // 1
  @Test
  void 공고_성공_수집_기록의_range_end_최댓값이_collectedAt이다() throws Exception {
    insertLog("BID", "SUCCESS", "2026-12-08 09:00:00");
    insertLog("BID", "SUCCESS", "2026-12-08 10:00:00");
    insertLog("BID", "FAILED", "2026-12-08 11:00:00");
    insertLog("PRE_SPEC", "SUCCESS", "2026-12-08 12:00:00");

    mockMvc
        .perform(get("/api/agencies/RV19A1"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.collectedAt").value("2026-12-08T10:00:00+09:00"));
  }

  // 2
  @Test
  void 수집_기록이_없으면_collectedAt은_null이고_나머지_칸은_그대로다() throws Exception {
    String body =
        mockMvc
            .perform(get("/api/agencies/RV19A1"))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();

    JsonNode data = objectMapper.readTree(body).path("data");
    assertThat(data.has("collectedAt")).isTrue();
    assertThat(data.path("collectedAt").isNull()).isTrue();
    assertThat(data.path("agencyName").asText()).isEqualTo("가기관");
    assertThat(data.has("openBids")).isTrue();
    assertThat(data.has("recentBids")).isTrue();
    assertThat(data.has("reviewSummary")).isTrue();
  }

  // 3
  @Test
  void 없는_기관_코드면_404_AGENCY_NOT_FOUND이고_data는_null이다() throws Exception {
    insertLog("BID", "SUCCESS", "2026-12-08 10:00:00");

    mockMvc
        .perform(get("/api/agencies/NOPE"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error.code").value("AGENCY_NOT_FOUND"))
        .andExpect(jsonPath("$.data").doesNotExist());
  }
}
