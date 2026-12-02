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

/** FR-USER-04.4 회사 조건 저장 API. H2 + 고정 시계(KST 2026-12-01 10:00). */
@SpringBootTest
@AutoConfigureMockMvc
class CompanyConditionsPutTest {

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
    insertMember(3, 10, "gone@a.com", "탈퇴자", "OWNER", "INACTIVE");
    insertMember(4, 10, "park@a.com", "박구성", "MEMBER", "ACTIVE");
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

  private Map<String, Object> budgetRow(long companyId) {
    return jdbc.queryForMap(
        "SELECT budget_min, budget_max, negotiation_only FROM company WHERE id = ?", companyId);
  }

  private int count(String table, long companyId) {
    return jdbc.queryForObject(
        "SELECT COUNT(*) FROM " + table + " WHERE company_id = ?", Integer.class, companyId);
  }

  private void 회사_10은_처음_값_그대로() {
    assertThat(keywords(10, "INCLUDE")).containsExactly("클라우드", "AI");
    assertThat(keywords(10, "EXCLUDE")).containsExactly("유지보수");
    assertThat(categories(10)).containsExactly("정보통신", "소프트웨어");
    Map<String, Object> row = budgetRow(10);
    assertThat(((Number) row.get("BUDGET_MIN")).longValue()).isEqualTo(10000000L);
    assertThat(((Number) row.get("BUDGET_MAX")).longValue()).isEqualTo(9000000000L);
    assertThat(row.get("NEGOTIATION_ONLY")).isEqualTo(true);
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
  void 새_조건_6칸을_저장하면_200이고_저장된_값이_온다() throws Exception {
    // Given 김철수의 Access
    String token = access(1, 10);

    // When
    ResultActions result = putConditions(token, BODY_1);

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.includeKeywords[0]").value("보안"))
        .andExpect(jsonPath("$.data.includeKeywords[1]").value("클라우드"))
        .andExpect(jsonPath("$.data.includeKeywords.length()").value(2))
        .andExpect(jsonPath("$.data.excludeKeywords[0]").value("청소"))
        .andExpect(jsonPath("$.data.budgetMin").value(0))
        .andExpect(jsonPath("$.data.budgetMax").value(5000))
        .andExpect(jsonPath("$.data.categories[0]").value("건설"))
        .andExpect(jsonPath("$.data.negotiationOnly").value(false));
  }

  // 1
  @Test
  void 저장_바로_뒤_GET은_저장한_값과_같다() throws Exception {
    // Given 저장을 마친 김철수
    String token = access(1, 10);
    putConditions(token, BODY_1);

    // When
    ResultActions result = mockMvc.perform(get(PATH).header("Authorization", "Bearer " + token));

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.includeKeywords[0]").value("보안"))
        .andExpect(jsonPath("$.data.includeKeywords[1]").value("클라우드"))
        .andExpect(jsonPath("$.data.excludeKeywords[0]").value("청소"))
        .andExpect(jsonPath("$.data.budgetMin").value(0))
        .andExpect(jsonPath("$.data.budgetMax").value(5000))
        .andExpect(jsonPath("$.data.categories[0]").value("건설"))
        .andExpect(jsonPath("$.data.negotiationOnly").value(false));
  }

  // 2
  @Test
  void 관심_키워드만_보내면_나머지는_비워지고_응답도_비어_있다() throws Exception {
    // Given 예전 조건이 있는 김철수
    String token = access(1, 10);

    // When
    ResultActions result = putConditions(token, "{\"includeKeywords\":[\"보안\"]}");

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.includeKeywords[0]").value("보안"))
        .andExpect(jsonPath("$.data.excludeKeywords").isEmpty())
        .andExpect(jsonPath("$.data.categories").isEmpty())
        .andExpect(jsonPath("$.data.budgetMin").value(Matchers.nullValue()))
        .andExpect(jsonPath("$.data.budgetMax").value(Matchers.nullValue()))
        .andExpect(jsonPath("$.data.negotiationOnly").value(false));
  }

  // 2
  @Test
  void 관심_키워드만_보내면_예전_행이_DB에서_없어진다() throws Exception {
    // Given 예전 조건이 있는 김철수
    String token = access(1, 10);

    // When
    putConditions(token, "{\"includeKeywords\":[\"보안\"]}");

    // Then
    assertThat(keywords(10, "INCLUDE")).containsExactly("보안");
    assertThat(keywords(10, "EXCLUDE")).isEmpty();
    assertThat(categories(10)).isEmpty();
    Map<String, Object> row = budgetRow(10);
    assertThat(row.get("BUDGET_MIN")).isNull();
    assertThat(row.get("BUDGET_MAX")).isNull();
    assertThat(row.get("NEGOTIATION_ONLY")).isEqualTo(false);
  }

  // 3
  @Test
  void 빈_배열과_예산_null을_명시하면_200이고_빈_조건이_저장된다() throws Exception {
    // Given 예전 조건이 있는 김철수
    String token = access(1, 10);
    String body =
        "{\"includeKeywords\":[],\"excludeKeywords\":[],\"budgetMin\":null,"
            + "\"budgetMax\":null,\"categories\":[],\"negotiationOnly\":false}";

    // When
    ResultActions result = putConditions(token, body);

    // Then
    result.andExpect(status().isOk());
    assertThat(count("company_keyword", 10)).isZero();
    assertThat(count("company_category", 10)).isZero();
    Map<String, Object> row = budgetRow(10);
    assertThat(row.get("BUDGET_MIN")).isNull();
    assertThat(row.get("BUDGET_MAX")).isNull();
    assertThat(row.get("NEGOTIATION_ONLY")).isEqualTo(false);
  }

  // 3
  @Test
  void 본문이_빈_객체면_200이고_빈_조건이_저장된다() throws Exception {
    // Given 예전 조건이 있는 김철수
    String token = access(1, 10);

    // When
    ResultActions result = putConditions(token, "{}");

    // Then
    result.andExpect(status().isOk());
    assertThat(count("company_keyword", 10)).isZero();
    assertThat(count("company_category", 10)).isZero();
    Map<String, Object> row = budgetRow(10);
    assertThat(row.get("BUDGET_MIN")).isNull();
    assertThat(row.get("BUDGET_MAX")).isNull();
    assertThat(row.get("NEGOTIATION_ONLY")).isEqualTo(false);
  }

  // 4
  @Test
  void 같은_요청을_두_번_보내면_둘_다_200이고_행_수와_값이_같다() throws Exception {
    // Given 첫 요청을 마친 김철수
    String token = access(1, 10);
    putConditions(token, BODY_1).andExpect(status().isOk());

    // When
    ResultActions second = putConditions(token, BODY_1);

    // Then
    second.andExpect(status().isOk());
    assertThat(count("company_keyword", 10)).isEqualTo(3);
    assertThat(count("company_category", 10)).isEqualTo(1);
    assertThat(keywords(10, "INCLUDE")).containsExactly("보안", "클라우드");
    assertThat(keywords(10, "EXCLUDE")).containsExactly("청소");
    assertThat(categories(10)).containsExactly("건설");
  }

  // 5
  @Test
  void 저장_직후_같은_회사_구성원이_조회하면_새_값이_온다() throws Exception {
    // Given 김철수가 저장함
    putConditions(access(1, 10), BODY_1);

    // When 박구성(MEMBER, 회사 10)이 조회
    ResultActions result =
        mockMvc.perform(get(PATH).header("Authorization", "Bearer " + access(4, 10)));

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.includeKeywords[0]").value("보안"))
        .andExpect(jsonPath("$.data.excludeKeywords[0]").value("청소"))
        .andExpect(jsonPath("$.data.categories[0]").value("건설"));
  }

  // 5
  @Test
  void 저장해도_다른_회사_조건은_그대로다() throws Exception {
    // Given / When 김철수가 저장
    putConditions(access(1, 10), BODY_1);

    // Then 회사 20 그대로
    assertThat(keywords(20, "INCLUDE")).containsExactly("건축");
    assertThat(keywords(20, "EXCLUDE")).isEmpty();
    assertThat(categories(20)).containsExactly("건설");
    Map<String, Object> row = budgetRow(20);
    assertThat(((Number) row.get("BUDGET_MIN")).longValue()).isEqualTo(1000L);
    assertThat(((Number) row.get("BUDGET_MAX")).longValue()).isEqualTo(2000L);
    assertThat(row.get("NEGOTIATION_ONLY")).isEqualTo(false);
  }

  // 6
  @Test
  void 관심_키워드가_51자면_400이고_DB는_이전_값이다() throws Exception {
    // Given
    String body = "{\"includeKeywords\":[\"" + "가".repeat(51) + "\"]}";

    // When
    ResultActions result = putConditions(access(1, 10), body);

    // Then
    응답은_400_INVALID_INPUT(result);
    result.andExpect(jsonPath("$.error.message").value("관심 키워드는 한 개에 50자까지 넣을 수 있어요"));
    회사_10은_처음_값_그대로();
  }

  // 6
  @Test
  void 본문이_없으면_400이고_DB는_이전_값이다() throws Exception {
    // Given / When Content-Type은 JSON, 본문은 비어 있음
    ResultActions result = putConditions(access(1, 10), "");

    // Then
    응답은_400_INVALID_INPUT(result);
    회사_10은_처음_값_그대로();
  }

  // 7
  @Test
  void budgetMax가_Long_범위를_넘으면_400이고_DB는_이전_값이다() throws Exception {
    // Given / When
    ResultActions result = putConditions(access(1, 10), "{\"budgetMax\":9223372036854775808}");

    // Then
    응답은_400_INVALID_INPUT(result);
    회사_10은_처음_값_그대로();
  }

  // 7
  @Test
  void budgetMin이_불리언이면_400이고_DB는_이전_값이다() throws Exception {
    // Given / When
    ResultActions result = putConditions(access(1, 10), "{\"budgetMin\":true}");

    // Then
    응답은_400_INVALID_INPUT(result);
    회사_10은_처음_값_그대로();
  }

  // 7
  @Test
  void JSON이_깨졌으면_400이고_DB는_이전_값이다() throws Exception {
    // Given / When
    ResultActions result = putConditions(access(1, 10), "{\"includeKeywords\": [");

    // Then
    응답은_400_INVALID_INPUT(result);
    회사_10은_처음_값_그대로();
  }

  // 7
  @Test
  void budgetMin이_소수_1점5면_200이고_1로_저장된다() throws Exception {
    // Given / When
    ResultActions result = putConditions(access(1, 10), "{\"budgetMin\":1.5}");

    // Then
    result.andExpect(status().isOk());
    assertThat(((Number) budgetRow(10).get("BUDGET_MIN")).longValue()).isEqualTo(1L);
  }

  // 10
  @Test
  void INACTIVE_회원이면_401이고_DB는_그대로다() throws Exception {
    // Given 탈퇴(INACTIVE) 회원 3의 유효한 Access
    // When / Then
    응답은_401_UNAUTHORIZED(putConditions(access(3, 10), BODY_1));
    회사_10은_처음_값_그대로();
  }

  // 10
  @Test
  void 회원이_DB에_없으면_401이고_DB는_그대로다() throws Exception {
    // Given 토큰의 companyId는 10이지만 회원 999는 없음
    // When / Then
    응답은_401_UNAUTHORIZED(putConditions(access(999, 10), BODY_1));
    회사_10은_처음_값_그대로();
  }

  // 10 (회귀 보호)
  @Test
  void Access가_없으면_401이고_DB는_그대로다() throws Exception {
    // When / Then
    응답은_401_UNAUTHORIZED(
        mockMvc.perform(put(PATH).contentType(MediaType.APPLICATION_JSON).content(BODY_1)));
    회사_10은_처음_값_그대로();
  }
}
