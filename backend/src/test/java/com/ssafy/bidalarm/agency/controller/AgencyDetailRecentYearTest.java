package com.ssafy.bidalarm.agency.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** FR-REVIEW-01.10 GET /api/agencies/{code}의 recentYearBidCount. H2. */
@SpringBootTest
@AutoConfigureMockMvc
class AgencyDetailRecentYearTest {

  @Autowired MockMvc mockMvc;
  @Autowired JdbcTemplate jdbc;

  @BeforeEach
  void setUp() {
    jdbc.update("DELETE FROM agency WHERE code = 'RV110C'");
    jdbc.update("INSERT INTO agency (code, name) VALUES ('RV110C', '가기관')");
  }

  @AfterEach
  void tearDown() {
    jdbc.update("DELETE FROM agency WHERE code = 'RV110C'");
  }

  // 9
  @Test
  void 공고_없는_기관의_recentYearBidCount는_키가_있고_숫자_0이다() throws Exception {
    mockMvc
        .perform(get("/api/agencies/RV110C"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.recentYearBidCount").isNumber())
        .andExpect(jsonPath("$.data.recentYearBidCount").value(0));
  }
}
