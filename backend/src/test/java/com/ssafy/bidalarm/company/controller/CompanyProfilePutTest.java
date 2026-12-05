package com.ssafy.bidalarm.company.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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

/** FR-USER-03.4 회사 프로필 저장 API. H2 + 고정 시계(KST 2026-12-01 10:00). */
@SpringBootTest
@AutoConfigureMockMvc
class CompanyProfilePutTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String PATH = "/api/companies/me";
  private static final String BODY_1 =
      "{\"name\":\"새이름건설\",\"businessNo\":\"123-45-67890\",\"region\":\"경기도 수원시\","
          + "\"industry\":\"  소프트웨어 개발  \"}";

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
        "INSERT INTO company (id, name, business_no, region, industry, budget_min, budget_max,"
            + " negotiation_only) VALUES (10, '가나다건설', '1111111111', '부산광역시', '설비 공사',"
            + " 10000000, 9000000000, TRUE)");
    jdbc.update(
        "INSERT INTO company (id, name, business_no, region, industry, budget_min, budget_max,"
            + " negotiation_only) VALUES (20, '라마바설비', '9876543210', '대구광역시', '전기 공사',"
            + " 1000, 2000, FALSE)");
    insertMember(1, 10, "kim@a.com", "김철수", "OWNER", "ACTIVE");
    insertMember(2, 20, "lee@b.com", "이영희", "OWNER", "ACTIVE");
    insertMember(3, 10, "gone@a.com", "탈퇴자", "OWNER", "INACTIVE");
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

  private ResultActions putProfile(String accessToken, String body) throws Exception {
    return mockMvc.perform(
        put(PATH)
            .header("Authorization", "Bearer " + accessToken)
            .contentType(MediaType.APPLICATION_JSON)
            .content(body));
  }

  private ResultActions getProfile(String accessToken) throws Exception {
    return mockMvc.perform(get(PATH).header("Authorization", "Bearer " + accessToken));
  }

  private Map<String, Object> companyRow(long companyId) {
    return jdbc.queryForMap(
        "SELECT name, business_no, region, industry, budget_min, budget_max, negotiation_only"
            + " FROM company WHERE id = ?",
        companyId);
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

  private void 회사_10의_4칸은_처음_값_그대로() {
    Map<String, Object> row = companyRow(10);
    assertThat(row.get("NAME")).isEqualTo("가나다건설");
    assertThat(row.get("BUSINESS_NO")).isEqualTo("1111111111");
    assertThat(row.get("REGION")).isEqualTo("부산광역시");
    assertThat(row.get("INDUSTRY")).isEqualTo("설비 공사");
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
  void 대표가_4칸을_저장하면_200이고_정리된_값과_id_licenses가_온다() throws Exception {
    // Given 김철수(회사 10, 값이 있는 회사)의 Access
    String token = access(1, 10);

    // When
    ResultActions result = putProfile(token, BODY_1);

    // Then
    result.andExpect(status().isOk());
    String json = result.andReturn().getResponse().getContentAsString();
    JsonNode data = objectMapper.readTree(json).path("data");
    List<String> keys = new ArrayList<>();
    data.fieldNames().forEachRemaining(keys::add);
    assertThat(keys)
        .containsExactlyInAnyOrder("id", "name", "businessNo", "region", "industry", "licenses");
    assertThat(data.path("id").asLong()).isEqualTo(10L);
    assertThat(data.path("name").asText()).isEqualTo("새이름건설");
    assertThat(data.path("businessNo").asText()).isEqualTo("1234567890");
    assertThat(data.path("region").asText()).isEqualTo("경기도 수원시");
    assertThat(data.path("industry").asText()).isEqualTo("소프트웨어 개발");
    assertThat(data.path("licenses").isArray()).isTrue();
    assertThat(data.path("licenses")).isEmpty();
  }

  // 1
  @Test
  void 저장하면_DB에_하이픈_없는_사업자번호와_정리된_값이_들어간다() throws Exception {
    // Given
    String token = access(1, 10);

    // When
    putProfile(token, BODY_1);

    // Then
    Map<String, Object> row = companyRow(10);
    assertThat(row.get("NAME")).isEqualTo("새이름건설");
    assertThat(row.get("BUSINESS_NO")).isEqualTo("1234567890");
    assertThat(row.get("REGION")).isEqualTo("경기도 수원시");
    assertThat(row.get("INDUSTRY")).isEqualTo("소프트웨어 개발");
  }

  // 1
  @Test
  void 저장_바로_뒤_GET의_data는_PUT의_data와_같다() throws Exception {
    // Given
    String token = access(1, 10);
    ResultActions put = putProfile(token, BODY_1);
    put.andExpect(status().isOk());
    JsonNode putData =
        objectMapper.readTree(put.andReturn().getResponse().getContentAsString()).path("data");

    // When
    ResultActions get = getProfile(token);

    // Then
    get.andExpect(status().isOk());
    JsonNode getData =
        objectMapper.readTree(get.andReturn().getResponse().getContentAsString()).path("data");
    assertThat(putData.isObject()).isTrue();
    assertThat(getData).isEqualTo(putData);
  }

  // 2
  @Test
  void name만_보내면_나머지_3칸은_응답과_DB에서_null이다() throws Exception {
    // Given 값이 있는 회사 10
    String token = access(1, 10);

    // When
    ResultActions result = putProfile(token, "{\"name\":\"새이름\"}");

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.name").value("새이름"))
        .andExpect(jsonPath("$.data").value(Matchers.hasKey("businessNo")))
        .andExpect(jsonPath("$.data").value(Matchers.hasKey("region")))
        .andExpect(jsonPath("$.data").value(Matchers.hasKey("industry")))
        .andExpect(jsonPath("$.data.businessNo").value(Matchers.nullValue()))
        .andExpect(jsonPath("$.data.region").value(Matchers.nullValue()))
        .andExpect(jsonPath("$.data.industry").value(Matchers.nullValue()));
    Map<String, Object> row = companyRow(10);
    assertThat(row.get("NAME")).isEqualTo("새이름");
    assertThat(row.get("BUSINESS_NO")).isNull();
    assertThat(row.get("REGION")).isNull();
    assertThat(row.get("INDUSTRY")).isNull();
  }

  // 3
  @Test
  void 회사명을_바꾸면_members_me의_companyName도_새_값이다() throws Exception {
    // Given
    String token = access(1, 10);
    putProfile(token, BODY_1).andExpect(status().isOk());

    // When
    ResultActions result =
        mockMvc.perform(get("/api/members/me").header("Authorization", "Bearer " + token));

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.data.companyName").value("새이름건설"));
  }

  // 4
  @Test
  void 다른_회사가_쓰는_사업자번호로_저장해도_200이다() throws Exception {
    // Given 회사 20이 쓰는 번호
    String token = access(1, 10);

    // When
    ResultActions result = putProfile(token, "{\"name\":\"새이름\",\"businessNo\":\"9876543210\"}");

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.data.businessNo").value("9876543210"));
    assertThat(companyRow(10).get("BUSINESS_NO")).isEqualTo("9876543210");
  }

  // 5
  @Test
  void 저장해도_다른_회사의_행과_조건은_그대로다() throws Exception {
    // Given / When 김철수가 저장
    putProfile(access(1, 10), BODY_1).andExpect(status().isOk());
    assertThat(companyRow(10).get("NAME")).isEqualTo("새이름건설");

    // Then 회사 20 그대로
    Map<String, Object> row = companyRow(20);
    assertThat(row.get("NAME")).isEqualTo("라마바설비");
    assertThat(row.get("BUSINESS_NO")).isEqualTo("9876543210");
    assertThat(row.get("REGION")).isEqualTo("대구광역시");
    assertThat(row.get("INDUSTRY")).isEqualTo("전기 공사");
    assertThat(((Number) row.get("BUDGET_MIN")).longValue()).isEqualTo(1000L);
    assertThat(((Number) row.get("BUDGET_MAX")).longValue()).isEqualTo(2000L);
    assertThat(row.get("NEGOTIATION_ONLY")).isEqualTo(false);
    assertThat(keywords(20, "INCLUDE")).containsExactly("건축");
    assertThat(keywords(20, "EXCLUDE")).isEmpty();
    assertThat(categories(20)).containsExactly("건설");
  }

  // 5
  @Test
  void 저장해도_우리_회사의_예산_협상_키워드_분류는_그대로다() throws Exception {
    // Given / When
    putProfile(access(1, 10), BODY_1).andExpect(status().isOk());
    assertThat(companyRow(10).get("NAME")).isEqualTo("새이름건설");

    // Then
    Map<String, Object> row = companyRow(10);
    assertThat(((Number) row.get("BUDGET_MIN")).longValue()).isEqualTo(10000000L);
    assertThat(((Number) row.get("BUDGET_MAX")).longValue()).isEqualTo(9000000000L);
    assertThat(row.get("NEGOTIATION_ONLY")).isEqualTo(true);
    assertThat(keywords(10, "INCLUDE")).containsExactly("클라우드", "AI");
    assertThat(keywords(10, "EXCLUDE")).containsExactly("유지보수");
    assertThat(categories(10)).containsExactly("정보통신", "소프트웨어");
  }

  // 6
  @Test
  void 본문에_다른_회사_id가_와도_무시하고_우리_회사만_바뀐다() throws Exception {
    // Given
    String body = "{\"id\":20,\"name\":\"새이름\"}";

    // When
    ResultActions result = putProfile(access(1, 10), body);

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.id").value(10))
        .andExpect(jsonPath("$.data.name").value("새이름"));
    assertThat(companyRow(10).get("NAME")).isEqualTo("새이름");
    assertThat(companyRow(20).get("NAME")).isEqualTo("라마바설비");
  }

  // 7
  @Test
  void name이_없으면_400_회사명_문구이고_DB는_이전_값이다() throws Exception {
    // Given 다른 칸은 새 값
    String body = "{\"businessNo\":\"123-45-67890\",\"region\":\"경기도 수원시\",\"industry\":\"개발\"}";

    // When
    ResultActions result = putProfile(access(1, 10), body);

    // Then
    응답은_400_INVALID_INPUT(result);
    result.andExpect(jsonPath("$.error.message").value("회사명은 1~100자로 입력해 주세요"));
    회사_10의_4칸은_처음_값_그대로();
  }

  // 8
  @Test
  void 지역이_목록에_없으면_400_지역_문구이고_회사명도_그대로다() throws Exception {
    // Given 회사명은 맞고 지역만 틀림
    String body = "{\"name\":\"새이름건설\",\"region\":\"광주광역시\"}";

    // When
    ResultActions result = putProfile(access(1, 10), body);

    // Then
    응답은_400_INVALID_INPUT(result);
    result.andExpect(jsonPath("$.error.message").value("소재 지역은 목록에서 골라 주세요"));
    회사_10의_4칸은_처음_값_그대로();
  }

  // 9
  @Test
  void 본문이_없으면_400이고_DB는_이전_값이다() throws Exception {
    // Given / When Content-Type은 JSON, 본문은 비어 있음
    ResultActions result = putProfile(access(1, 10), "");

    // Then
    응답은_400_INVALID_INPUT(result);
    회사_10의_4칸은_처음_값_그대로();
  }

  // 9
  @Test
  void JSON이_깨졌으면_400이고_DB는_이전_값이다() throws Exception {
    // Given / When
    ResultActions result = putProfile(access(1, 10), "{\"name\": ");

    // Then
    응답은_400_INVALID_INPUT(result);
    회사_10의_4칸은_처음_값_그대로();
  }

  // 10 (회귀 보호)
  @Test
  void Access가_없으면_401이고_DB는_그대로다() throws Exception {
    // When / Then
    응답은_401_UNAUTHORIZED(
        mockMvc.perform(put(PATH).contentType(MediaType.APPLICATION_JSON).content(BODY_1)));
    회사_10의_4칸은_처음_값_그대로();
  }

  // 10
  @Test
  void INACTIVE_회원이면_401이고_DB는_그대로다() throws Exception {
    // Given 탈퇴(INACTIVE) 대표 3의 유효한 Access
    // When / Then
    응답은_401_UNAUTHORIZED(putProfile(access(3, 10), BODY_1));
    회사_10의_4칸은_처음_값_그대로();
  }
}
