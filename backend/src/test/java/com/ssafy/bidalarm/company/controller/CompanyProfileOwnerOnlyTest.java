package com.ssafy.bidalarm.company.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Map;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** FR-USER-03.5 회사 프로필 PUT은 대표만. H2 + 고정 시계(KST 2026-12-01 10:00). */
@SpringBootTest
@AutoConfigureMockMvc
class CompanyProfileOwnerOnlyTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String PATH = "/api/companies/me";
  private static final String BODY_1 =
      "{\"name\":\"새이름건설\",\"businessNo\":\"123-45-67890\",\"region\":\"경기도 수원시\","
          + "\"industry\":\"소프트웨어 개발\"}";
  private static final String BODY_NAME_101 =
      "{\"name\":\"" + "가".repeat(101) + "\",\"region\":\"경기도 수원시\"}";

  @TestConfiguration
  static class TestBeans {
    @Bean
    @Primary
    Clock fixedClock() {
      return Clock.fixed(Instant.parse("2026-12-01T01:00:00Z"), KST);
    }
  }

  @Autowired MockMvc mockMvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired AccessTokenProvider accessTokenProvider;
  @Autowired PasswordEncoder passwordEncoder;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update(
        "INSERT INTO company (id, name, business_no, region, industry, budget_min, budget_max,"
            + " negotiation_only) VALUES (10, '가나다건설', '1111111111', '부산광역시', '설비 공사',"
            + " 10000000, 9000000000, TRUE)");
    insertMember(4, 10, "park@a.com", "박구성", "MEMBER", "ACTIVE");
    insertMember(5, 10, "gone@a.com", "탈퇴구성", "MEMBER", "INACTIVE");
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM refresh_token");
    jdbc.update("DELETE FROM member");
    jdbc.update("DELETE FROM company");
  }

  private void insertMember(
      long id, long companyId, String email, String name, String role, String status) {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (?, ?, ?, ?, ?, ?, ?)",
        id,
        companyId,
        email,
        passwordEncoder.encode("abcd1234"),
        name,
        role,
        status);
  }

  // 토큰의 role 값은 판정에 쓰이지 않고 DB에서 다시 읽는다 (정한 것 8번)
  private String access(long memberId, long companyId) {
    return accessTokenProvider.issue(memberId, companyId, "OWNER").token();
  }

  private ResultActions putProfile(String accessToken, String body) throws Exception {
    return mockMvc.perform(
        put(PATH)
            .header("Authorization", "Bearer " + accessToken)
            .contentType(MediaType.APPLICATION_JSON)
            .content(body));
  }

  private void 회사_10의_4칸은_처음_값_그대로() {
    Map<String, Object> row =
        jdbc.queryForMap("SELECT name, business_no, region, industry FROM company WHERE id = 10");
    assertThat(row.get("NAME")).isEqualTo("가나다건설");
    assertThat(row.get("BUSINESS_NO")).isEqualTo("1111111111");
    assertThat(row.get("REGION")).isEqualTo("부산광역시");
    assertThat(row.get("INDUSTRY")).isEqualTo("설비 공사");
  }

  private void 응답은_403_FORBIDDEN(ResultActions r) throws Exception {
    r.andExpect(status().isForbidden())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
  }

  private void 응답은_400_INVALID_INPUT(ResultActions r) throws Exception {
    r.andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }

  private void 응답은_401_UNAUTHORIZED(ResultActions r) throws Exception {
    r.andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
  }

  // 1
  @Test
  void 구성원이_맞는_값으로_저장하면_403과_정해진_응답이_오고_DB는_그대로다() throws Exception {
    // Given 박구성(MEMBER)
    // When
    ResultActions result = putProfile(access(4, 10), BODY_1);

    // Then
    result
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.data").value(Matchers.nullValue()))
        .andExpect(jsonPath("$.error.code").value("FORBIDDEN"))
        .andExpect(jsonPath("$.error.message").value("대표만 수정할 수 있어요"));
    회사_10의_4칸은_처음_값_그대로();
  }

  // 2
  @Test
  void 구성원이_회사명_101자를_보내도_403이고_DB는_그대로다() throws Exception {
    // Given / When
    ResultActions result = putProfile(access(4, 10), BODY_NAME_101);

    // Then
    응답은_403_FORBIDDEN(result);
    회사_10의_4칸은_처음_값_그대로();
  }

  // 3
  @Test
  void 구성원이_본문_없이_보내도_403이고_DB는_그대로다() throws Exception {
    // Given / When Content-Type은 JSON, 본문은 비어 있음
    ResultActions result = putProfile(access(4, 10), "");

    // Then
    응답은_403_FORBIDDEN(result);
    회사_10의_4칸은_처음_값_그대로();
  }

  // 4 (회귀 보호)
  @Test
  void 구성원이_깨진_JSON을_보내면_400이고_DB는_그대로다() throws Exception {
    // Given / When
    ResultActions result = putProfile(access(4, 10), "{\"name\": ");

    // Then
    응답은_400_INVALID_INPUT(result);
    회사_10의_4칸은_처음_값_그대로();
  }

  // 5 (회귀 보호)
  @Test
  void INACTIVE_구성원이_맞는_값을_보내면_401이고_DB는_그대로다() throws Exception {
    // Given 탈퇴(INACTIVE) 구성원 5의 유효한 Access
    // When
    ResultActions result = putProfile(access(5, 10), BODY_1);

    // Then
    응답은_401_UNAUTHORIZED(result);
    회사_10의_4칸은_처음_값_그대로();
  }

  // 5 (회귀 보호)
  @Test
  void INACTIVE_구성원이_회사명_101자를_보내도_401이고_DB는_그대로다() throws Exception {
    // Given / When
    ResultActions result = putProfile(access(5, 10), BODY_NAME_101);

    // Then
    응답은_401_UNAUTHORIZED(result);
    회사_10의_4칸은_처음_값_그대로();
  }
}
