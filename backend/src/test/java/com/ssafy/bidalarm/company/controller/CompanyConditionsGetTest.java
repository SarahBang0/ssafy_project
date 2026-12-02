package com.ssafy.bidalarm.company.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** FR-USER-04.1 회사 조건 조회 API. H2 + 고정 시계(KST 2026-12-01 10:00). */
@SpringBootTest
@AutoConfigureMockMvc
class CompanyConditionsGetTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String PATH = "/api/companies/me/conditions";

  @TestConfiguration
  static class TestBeans {
    @Bean
    @Primary
    Clock fixedClock() {
      return Clock.fixed(Instant.parse("2026-12-01T01:00:00Z"), KST);
    }
  }

  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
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
    jdbc.update("INSERT INTO company (id, name) VALUES (30, '빈회사')");
    insertMember(1, 10, "kim@a.com", "김철수", "OWNER", "ACTIVE");
    insertMember(2, 20, "lee@b.com", "이영희", "OWNER", "ACTIVE");
    insertMember(3, 10, "gone@a.com", "탈퇴자", "OWNER", "INACTIVE");
    insertMember(4, 10, "park@a.com", "박구성", "MEMBER", "ACTIVE");
    insertMember(5, 30, "choi@c.com", "최빈", "OWNER", "ACTIVE");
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

  private String access(long memberId, long companyId) {
    return accessTokenProvider.issue(memberId, companyId, "OWNER").token();
  }

  private ResultActions conditions(String accessToken) throws Exception {
    return mockMvc.perform(get(PATH).header("Authorization", "Bearer " + accessToken));
  }

  private void 응답은_401_UNAUTHORIZED(ResultActions r) throws Exception {
    r.andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
  }

  // 1
  @Test
  void 회사_조건이_있으면_200이고_data는_6개_키로_내_회사_값만_온다() throws Exception {
    // Given 김철수(회사 10)의 Access
    String token = access(1, 10);

    // When
    ResultActions result = conditions(token);

    // Then
    result.andExpect(status().isOk());
    String json = result.andReturn().getResponse().getContentAsString();
    JsonNode data = objectMapper.readTree(json).path("data");
    List<String> keys = new ArrayList<>();
    data.fieldNames().forEachRemaining(keys::add);
    assertThat(keys)
        .containsExactlyInAnyOrder(
            "includeKeywords",
            "excludeKeywords",
            "budgetMin",
            "budgetMax",
            "categories",
            "negotiationOnly");
    assertThat(objectMapper.convertValue(data.path("includeKeywords"), List.class))
        .containsExactly("클라우드", "AI");
    assertThat(objectMapper.convertValue(data.path("excludeKeywords"), List.class))
        .containsExactly("유지보수");
    assertThat(data.path("budgetMin").asLong()).isEqualTo(10000000L);
    assertThat(data.path("budgetMax").asLong()).isEqualTo(9000000000L);
    assertThat(objectMapper.convertValue(data.path("categories"), List.class))
        .containsExactly("정보통신", "소프트웨어");
    assertThat(data.path("negotiationOnly").asBoolean()).isTrue();
  }

  // 2
  @Test
  void 조건이_하나도_없으면_빈_배열_null_false로_온다() throws Exception {
    // Given 최빈(회사 30, 조건 없음)의 Access
    String token = access(5, 30);

    // When
    ResultActions result = conditions(token);

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.includeKeywords").isEmpty())
        .andExpect(jsonPath("$.data.excludeKeywords").isEmpty())
        .andExpect(jsonPath("$.data.budgetMin").value(Matchers.nullValue()))
        .andExpect(jsonPath("$.data.budgetMax").value(Matchers.nullValue()))
        .andExpect(jsonPath("$.data.categories").isEmpty())
        .andExpect(jsonPath("$.data.negotiationOnly").value(false));
  }

  // 3
  @Test
  void 예산_상한만_있으면_하한은_null이고_상한만_온다() throws Exception {
    // Given 회사 30에 budget_max만 5000
    jdbc.update("UPDATE company SET budget_max = 5000 WHERE id = 30");
    String token = access(5, 30);

    // When
    ResultActions result = conditions(token);

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.budgetMin").value(Matchers.nullValue()))
        .andExpect(jsonPath("$.data.budgetMax").value(5000));
  }

  // 4
  @Test
  void 구성원도_같은_회사_조건을_조회한다() throws Exception {
    // Given 박구성(MEMBER, 회사 10)의 Access
    String token = access(4, 10);

    // When
    ResultActions result = conditions(token);

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.includeKeywords[0]").value("클라우드"))
        .andExpect(jsonPath("$.data.includeKeywords[1]").value("AI"))
        .andExpect(jsonPath("$.data.excludeKeywords[0]").value("유지보수"))
        .andExpect(jsonPath("$.data.budgetMin").value(10000000))
        .andExpect(jsonPath("$.data.budgetMax").value(9000000000L))
        .andExpect(jsonPath("$.data.categories[0]").value("정보통신"))
        .andExpect(jsonPath("$.data.categories[1]").value("소프트웨어"))
        .andExpect(jsonPath("$.data.negotiationOnly").value(true));
  }

  // 5
  @Test
  void INACTIVE_회원이면_401이다() throws Exception {
    // Given 탈퇴(INACTIVE) 회원 3의 유효한 Access
    String token = access(3, 10);

    // When / Then
    응답은_401_UNAUTHORIZED(conditions(token));
  }

  // 6
  @Test
  void 회원이_DB에_없으면_401이다() throws Exception {
    // Given 토큰의 companyId는 10이지만 회원 999는 없음
    String token = access(999, 10);

    // When / Then
    응답은_401_UNAUTHORIZED(conditions(token));
  }

  // 7 (회귀 보호)
  @Test
  void Access가_없으면_401이다() throws Exception {
    // When / Then
    응답은_401_UNAUTHORIZED(mockMvc.perform(get(PATH)));
  }

  // 7 (회귀 보호)
  @Test
  void 서명이_틀린_Access면_401이다() throws Exception {
    // Given 다른 비밀키로 서명한 토큰
    String forged =
        new AccessTokenProvider(
                "another-secret-another-secret-another-secret-0123456789",
                Clock.fixed(Instant.parse("2026-12-01T01:00:00Z"), KST))
            .issue(1L, 10L, "OWNER")
            .token();

    // When / Then
    응답은_401_UNAUTHORIZED(conditions(forged));
  }

  // 8
  @Test
  void 관심_키워드는_id_오름차순으로_온다() throws Exception {
    // Given 회사 10의 INCLUDE 행을 지우고 id110 「나」, id105 「다」 순서로 INSERT
    jdbc.update("DELETE FROM company_keyword WHERE company_id = 10 AND type = 'INCLUDE'");
    insertKeyword(110, 10, "INCLUDE", "나");
    insertKeyword(105, 10, "INCLUDE", "다");
    String token = access(1, 10);

    // When
    ResultActions result = conditions(token);

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.includeKeywords[0]").value("다"))
        .andExpect(jsonPath("$.data.includeKeywords[1]").value("나"));
  }
}
