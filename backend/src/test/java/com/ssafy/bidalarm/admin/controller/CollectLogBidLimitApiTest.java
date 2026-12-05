package com.ssafy.bidalarm.admin.controller;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

/** FR-DATA-07.5 관리자 수집 이력에 BID_LIMIT 종류. H2 + MockMvc. 기존 관리자 테스트는 그대로 둔다. */
@SpringBootTest
@AutoConfigureMockMvc
class CollectLogBidLimitApiTest {

  private static final String URL = "/api/admin/collect-logs";
  private static final String PASSWORD = "abcd1234";

  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired JdbcTemplate jdbc;
  @Autowired PasswordEncoder passwordEncoder;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (1, 10, 'admin@a.com', ?, '이름', 'MEMBER', 'ACTIVE')",
        passwordEncoder.encode(PASSWORD));
    jdbc.update("UPDATE member SET admin = TRUE WHERE id = 1");
    insertLog("BID", "2026-12-05 12:00:00");
    insertLog("PRE_SPEC", "2026-12-05 13:00:00");
    insertLog("BID_LIMIT", "2026-12-05 14:00:00");
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM collect_log");
    jdbc.update("DELETE FROM refresh_token");
    jdbc.update("DELETE FROM member");
    jdbc.update("DELETE FROM company");
  }

  private void insertLog(String jobType, String startedAt) {
    jdbc.update(
        "INSERT INTO collect_log (job_type, range_start, range_end, status, started_at)"
            + " VALUES (?, '2026-12-05 10:00:00', '2026-12-05 12:00:00', 'SUCCESS', ?)",
        jobType,
        startedAt);
  }

  private String adminToken() throws Exception {
    Map<String, String> body = new LinkedHashMap<>();
    body.put("email", "admin@a.com");
    body.put("password", PASSWORD);
    MvcResult r =
        mockMvc
            .perform(
                post("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(body)))
            .andExpect(status().isOk())
            .andReturn();
    return objectMapper
        .readTree(r.getResponse().getContentAsString())
        .path("data")
        .path("accessToken")
        .asText();
  }

  // 07.5-10 ①
  @Test
  void jobType_BID_LIMIT으로_거르면_BID_LIMIT_행만_나온다() throws Exception {
    // Given
    String token = adminToken();

    // When
    ResultActions result =
        mockMvc.perform(
            get(URL).header("Authorization", "Bearer " + token).param("jobType", "BID_LIMIT"));

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items.length()").value(1))
        .andExpect(jsonPath("$.data.items[0].jobType").value("BID_LIMIT"))
        .andExpect(jsonPath("$.data.totalCount").value(1));
  }

  // 07.5-10 ②
  @Test
  void 종류를_거르지_않으면_BID_LIMIT도_함께_나온다() throws Exception {
    // Given
    String token = adminToken();

    // When
    ResultActions result = mockMvc.perform(get(URL).header("Authorization", "Bearer " + token));

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.totalCount").value(3))
        .andExpect(
            jsonPath("$.data.items[*].jobType")
                .value(containsInAnyOrder("BID", "PRE_SPEC", "BID_LIMIT")));
  }
}
