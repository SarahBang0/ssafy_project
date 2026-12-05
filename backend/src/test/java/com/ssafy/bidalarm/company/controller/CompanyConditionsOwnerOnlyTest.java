package com.ssafy.bidalarm.company.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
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

/** FR-USER-04.5 회사 조건 PUT은 대표만. H2 + 고정 시계(KST 2026-12-01 10:00). */
@SpringBootTest
@AutoConfigureMockMvc
class CompanyConditionsOwnerOnlyTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String PATH = "/api/companies/me/conditions";
  private static final String BODY_1 =
      "{\"includeKeywords\":[\" 보안 \",\"클라우드\"],\"excludeKeywords\":[\"청소\"],"
          + "\"budgetMin\":0,\"budgetMax\":5000,\"categories\":[\"건설\"],"
          + "\"negotiationOnly\":false}";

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
        "INSERT INTO company (id, name, budget_min, budget_max, negotiation_only)"
            + " VALUES (10, '가나다건설', 10000000, 9000000000, TRUE)");
    jdbc.update(
        "INSERT INTO company (id, name, budget_min, budget_max, negotiation_only)"
            + " VALUES (20, '라마바설비', 1000, 2000, FALSE)");
    insertMember(1, 10, "kim@a.com", "김철수", "OWNER", "ACTIVE");
    insertMember(2, 20, "lee@b.com", "이영희", "OWNER", "ACTIVE");
    insertMember(4, 10, "park@a.com", "박구성", "MEMBER", "ACTIVE");
    insertMember(5, 10, "gone@a.com", "탈퇴구성", "MEMBER", "INACTIVE");
    insertKeyword(101, 10, "INCLUDE", "클라우드");
    insertKeyword(102, 10, "INCLUDE", "AI");
    insertKeyword(103, 10, "EXCLUDE", "유지보수");
    insertKeyword(104, 20, "INCLUDE", "건축");
    insertCategory(201, 10, "정보통신");
    insertCategory(202, 10, "소프트웨어");
    insertCategory(203, 20, "건설");
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM company_keyword");
    jdbc.update("DELETE FROM company_category");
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

  private void insertKeyword(long id, long companyId, String type, String keyword) {
    jdbc.update(
        "INSERT INTO company_keyword (id, company_id, type, keyword) VALUES (?, ?, ?, ?)",
        id,
        companyId,
        type,
        keyword);
  }

  private void insertCategory(long id, long companyId, String name) {
    jdbc.update(
        "INSERT INTO company_category (id, company_id, category_name) VALUES (?, ?, ?)",
        id,
        companyId,
        name);
  }

  // 토큰의 role 값은 판정에 쓰이지 않고 DB에서 다시 읽는다 (정한 것 8번)
  private String access(long memberId, long companyId) {
    return accessTokenProvider.issue(memberId, companyId, "OWNER").token();
  }

  private ResultActions putConditions(String accessToken, String body) throws Exception {
    return mockMvc.perform(
        put(PATH)
            .header("Authorization", "Bearer " + accessToken)
            .contentType(MediaType.APPLICATION_JSON)
            .content(body));
  }

  private List<String> keywords(long companyId, String type) {
    return jdbc.queryForList(
        "SELECT keyword FROM company_keyword WHERE company_id = ? AND type = ? ORDER BY id",
        String.class,
        companyId,
        type);
  }

  private List<String> categories(long companyId) {
    return jdbc.queryForList(
        "SELECT category_name FROM company_category WHERE company_id = ? ORDER BY id",
        String.class,
        companyId);
  }

  private void 회사_10은_처음_값_그대로() {
    assertThat(keywords(10, "INCLUDE")).containsExactly("클라우드", "AI");
    assertThat(keywords(10, "EXCLUDE")).containsExactly("유지보수");
    assertThat(categories(10)).containsExactly("정보통신", "소프트웨어");
    Map<String, Object> row =
        jdbc.queryForMap(
            "SELECT budget_min, budget_max, negotiation_only FROM company WHERE id = 10");
    assertThat(((Number) row.get("BUDGET_MIN")).longValue()).isEqualTo(10000000L);
    assertThat(((Number) row.get("BUDGET_MAX")).longValue()).isEqualTo(9000000000L);
    assertThat(row.get("NEGOTIATION_ONLY")).isEqualTo(true);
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
  void 구성원이_맞는_본문으로_저장하면_403과_정해진_응답이_온다() throws Exception {
    // Given 박구성(MEMBER)
    // When
    ResultActions result = putConditions(access(4, 10), BODY_1);

    // Then
    result
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.data").value(Matchers.nullValue()))
        .andExpect(jsonPath("$.error.code").value("FORBIDDEN"))
        .andExpect(jsonPath("$.error.message").value("대표만 수정할 수 있어요"));
  }

  // 1
  @Test
  void 구성원이_저장하면_DB는_그대로다() throws Exception {
    // Given 박구성(MEMBER)
    // When
    putConditions(access(4, 10), BODY_1);

    // Then
    회사_10은_처음_값_그대로();
  }

  // 2
  @Test
  void 구성원이_예산_음수를_보내도_403이고_DB는_그대로다() throws Exception {
    // Given / When
    ResultActions result = putConditions(access(4, 10), "{\"budgetMin\":-1}");

    // Then
    응답은_403_FORBIDDEN(result);
    회사_10은_처음_값_그대로();
  }

  // 2
  @Test
  void 구성원이_관심_키워드_51자를_보내도_403이고_DB는_그대로다() throws Exception {
    // Given / When
    ResultActions result =
        putConditions(access(4, 10), "{\"includeKeywords\":[\"" + "가".repeat(51) + "\"]}");

    // Then
    응답은_403_FORBIDDEN(result);
    회사_10은_처음_값_그대로();
  }

  // 3
  @Test
  void 구성원이_본문_없이_보내도_403이고_DB는_그대로다() throws Exception {
    // Given / When Content-Type은 JSON, 본문은 비어 있음
    ResultActions result = putConditions(access(4, 10), "");

    // Then
    응답은_403_FORBIDDEN(result);
    회사_10은_처음_값_그대로();
  }

  // 3
  @Test
  void 구성원이_빈_객체를_보내도_403이고_DB는_그대로다() throws Exception {
    // Given / When
    ResultActions result = putConditions(access(4, 10), "{}");

    // Then
    응답은_403_FORBIDDEN(result);
    회사_10은_처음_값_그대로();
  }

  // 4 (회귀 보호)
  @Test
  void 구성원이_깨진_JSON을_보내면_400이고_DB는_그대로다() throws Exception {
    // Given / When
    ResultActions result = putConditions(access(4, 10), "{\"includeKeywords\": [");

    // Then
    응답은_400_INVALID_INPUT(result);
    회사_10은_처음_값_그대로();
  }

  // 4 (회귀 보호)
  @Test
  void 구성원이_budgetMin을_불리언으로_보내면_400이고_DB는_그대로다() throws Exception {
    // Given / When
    ResultActions result = putConditions(access(4, 10), "{\"budgetMin\":true}");

    // Then
    응답은_400_INVALID_INPUT(result);
    회사_10은_처음_값_그대로();
  }

  // 5 (회귀 보호)
  @Test
  void INACTIVE_구성원이_맞는_본문을_보내면_401이고_DB는_그대로다() throws Exception {
    // Given 탈퇴(INACTIVE) 구성원 5의 유효한 Access
    // When
    ResultActions result = putConditions(access(5, 10), BODY_1);

    // Then
    응답은_401_UNAUTHORIZED(result);
    회사_10은_처음_값_그대로();
  }

  // 5 (회귀 보호)
  @Test
  void INACTIVE_구성원이_예산_음수를_보내도_401이고_DB는_그대로다() throws Exception {
    // Given / When
    ResultActions result = putConditions(access(5, 10), "{\"budgetMin\":-1}");

    // Then
    응답은_401_UNAUTHORIZED(result);
    회사_10은_처음_값_그대로();
  }

  // 6 (회귀 보호)
  @Test
  void 구성원도_조건을_조회하면_200이다() throws Exception {
    // Given / When
    ResultActions result =
        mockMvc.perform(get(PATH).header("Authorization", "Bearer " + access(4, 10)));

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.includeKeywords[0]").value("클라우드"));
  }

  // 7 (회귀 보호)
  @Test
  void 대표가_맞는_본문으로_저장하면_200이고_저장된다() throws Exception {
    // Given 김철수(OWNER)
    // When
    ResultActions result = putConditions(access(1, 10), BODY_1);

    // Then
    result.andExpect(status().isOk());
    assertThat(keywords(10, "INCLUDE")).containsExactly("보안", "클라우드");
    assertThat(keywords(10, "EXCLUDE")).containsExactly("청소");
    assertThat(categories(10)).containsExactly("건설");
  }
}
