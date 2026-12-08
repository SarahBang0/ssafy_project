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

/**
 * FR-BID-06.5 회사 프로필 칸(기업 규모 4값·직접생산·직접생산 품목, 12/08 디자인 시안 v1). H2 + 고정 시계(KST 2026-12-01 10:00).
 */
@SpringBootTest
@AutoConfigureMockMvc
class CompanyProfileScaleTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String PATH = "/api/companies/me";
  private static final String SCALE_MSG = "기업 규모는 목록에서 골라 주세요";
  private static final String DIRECT_MSG = "직접생산 여부는 예·아니오로 골라 주세요";
  private static final String INDUSTRY_MSG = "업종은 100자까지 입력할 수 있어요";
  private static final String ITEMS_MSG = "직접생산 품목은 200자까지 입력할 수 있어요";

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
        "INSERT INTO company (id, name, business_no, region, industry) VALUES (10, '가나다건설',"
            + " '1111111111', '부산광역시', '설비 공사')");
    insertMember(1, 10, "kim@a.com", "김철수", "OWNER");
    insertMember(2, 10, "park@a.com", "박구성", "MEMBER");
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

  private void insertMember(long id, long companyId, String email, String name, String role) {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (?, ?, ?, ?, ?, ?, 'ACTIVE')",
        id,
        companyId,
        email,
        passwordEncoder.encode("abcd1234"),
        name,
        role);
  }

  private String access(long memberId, String role) {
    return accessTokenProvider.issue(memberId, 10, role).token();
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

  private JsonNode dataOf(ResultActions r) throws Exception {
    return objectMapper.readTree(r.andReturn().getResponse().getContentAsString()).path("data");
  }

  private Map<String, Object> companyRow() {
    return jdbc.queryForMap(
        "SELECT name, region, industry, scale, direct_production, direct_production_items"
            + " FROM company WHERE id = 10");
  }

  private void DB_두_칸은_이전_값(String scale, Boolean directProduction) {
    Map<String, Object> row = companyRow();
    assertThat(row.get("SCALE")).isEqualTo(scale);
    assertThat(row.get("DIRECT_PRODUCTION")).isEqualTo(directProduction);
  }

  private void 응답은_400(ResultActions r, String message) throws Exception {
    r.andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"))
        .andExpect(jsonPath("$.error.message").value(message));
  }

  private String body(String scaleJson, String directJson) {
    StringBuilder sb = new StringBuilder("{\"name\":\"새이름건설\"");
    if (scaleJson != null) {
      sb.append(",\"scale\":").append(scaleJson);
    }
    if (directJson != null) {
      sb.append(",\"directProduction\":").append(directJson);
    }
    return sb.append("}").toString();
  }

  private void 회사에_MIDDLE_true를_넣는다() {
    jdbc.update("UPDATE company SET scale = 'MIDDLE', direct_production = TRUE WHERE id = 10");
  }

  // 1
  @Test
  void 가입_직후_회사를_조회하면_키_9개가_있고_세_칸은_null이다() throws Exception {
    // Given 두 칸이 NULL인 회사
    // When
    ResultActions result = getProfile(access(1, "OWNER"));

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.scale").value(Matchers.nullValue()))
        .andExpect(jsonPath("$.data.directProduction").value(Matchers.nullValue()))
        .andExpect(jsonPath("$.data.directProductionItems").value(Matchers.nullValue()));
    List<String> keys = new ArrayList<>();
    dataOf(result).fieldNames().forEachRemaining(keys::add);
    assertThat(keys)
        .containsExactlyInAnyOrder(
            "id",
            "name",
            "businessNo",
            "region",
            "industry",
            "licenses",
            "scale",
            "directProduction",
            "directProductionItems");
  }

  // 2
  @Test
  void DB에_SMALL_TRUE가_있으면_조회에_그_값이_온다() throws Exception {
    // Given
    jdbc.update("UPDATE company SET scale = 'SMALL', direct_production = TRUE WHERE id = 10");

    // When
    ResultActions result = getProfile(access(2, "MEMBER"));

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.scale").value("SMALL"))
        .andExpect(jsonPath("$.data.directProduction").value(true));
  }

  // 3
  @Test
  void 대표가_SME_false로_저장하면_응답_GET_DB가_같은_값이다() throws Exception {
    // Given
    String token = access(1, "OWNER");

    // When
    ResultActions put = putProfile(token, body("\"SME\"", "false"));

    // Then
    put.andExpect(status().isOk());
    JsonNode putData = dataOf(put);
    assertThat(putData.path("scale").asText()).isEqualTo("SME");
    assertThat(putData.path("directProduction").isBoolean()).isTrue();
    assertThat(putData.path("directProduction").asBoolean()).isFalse();
    ResultActions get = getProfile(token);
    get.andExpect(status().isOk());
    assertThat(dataOf(get)).isEqualTo(putData);
    DB_두_칸은_이전_값("SME", false);
  }

  // 4
  @Test
  void 양_끝_값_SMALL과_LARGE도_저장된다() throws Exception {
    // Given
    String token = access(1, "OWNER");

    // When / Then
    putProfile(token, body("\"SMALL\"", null))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.scale").value("SMALL"));
    assertThat(companyRow().get("SCALE")).isEqualTo("SMALL");
    putProfile(token, body("\"LARGE\"", null))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.scale").value("LARGE"));
    assertThat(companyRow().get("SCALE")).isEqualTo("LARGE");
  }

  // 5
  @Test
  void 두_키를_빼고_저장하면_두_칸이_null이_된다() throws Exception {
    // Given
    회사에_MIDDLE_true를_넣는다();

    // When
    ResultActions result = putProfile(access(1, "OWNER"), body(null, null));

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data").value(Matchers.hasKey("scale")))
        .andExpect(jsonPath("$.data").value(Matchers.hasKey("directProduction")))
        .andExpect(jsonPath("$.data.scale").value(Matchers.nullValue()))
        .andExpect(jsonPath("$.data.directProduction").value(Matchers.nullValue()));
    DB_두_칸은_이전_값(null, null);
  }

  // 5
  @Test
  void 두_키를_null로_저장하면_두_칸이_null이_된다() throws Exception {
    // Given
    회사에_MIDDLE_true를_넣는다();

    // When
    ResultActions result = putProfile(access(1, "OWNER"), body("null", "null"));

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.scale").value(Matchers.nullValue()))
        .andExpect(jsonPath("$.data.directProduction").value(Matchers.nullValue()));
    DB_두_칸은_이전_값(null, null);
  }

  // 6
  @Test
  void 규모_앞에_공백이_있으면_400_규모_문구이고_DB는_그대로다() throws Exception {
    // Given
    회사에_MIDDLE_true를_넣는다();

    // When / Then
    응답은_400(putProfile(access(1, "OWNER"), body("\" SMALL\"", null)), SCALE_MSG);
    DB_두_칸은_이전_값("MIDDLE", true);
  }

  // 6
  @Test
  void 규모가_소문자면_400_규모_문구이고_DB는_그대로다() throws Exception {
    // Given
    회사에_MIDDLE_true를_넣는다();

    // When / Then
    응답은_400(putProfile(access(1, "OWNER"), body("\"small\"", null)), SCALE_MSG);
    DB_두_칸은_이전_값("MIDDLE", true);
  }

  // 6
  @Test
  void 규모가_목록에_없으면_400_규모_문구이고_DB는_그대로다() throws Exception {
    // Given
    회사에_MIDDLE_true를_넣는다();

    // When / Then
    응답은_400(putProfile(access(1, "OWNER"), body("\"HUGE\"", null)), SCALE_MSG);
    DB_두_칸은_이전_값("MIDDLE", true);
  }

  // 6
  @Test
  void 규모가_숫자면_400_규모_문구이고_DB는_그대로다() throws Exception {
    // Given
    회사에_MIDDLE_true를_넣는다();

    // When / Then
    응답은_400(putProfile(access(1, "OWNER"), body("1", null)), SCALE_MSG);
    DB_두_칸은_이전_값("MIDDLE", true);
  }

  // 7
  @Test
  void 직접생산이_문자열_true면_400_직접생산_문구이고_DB는_그대로다() throws Exception {
    // Given
    회사에_MIDDLE_true를_넣는다();

    // When / Then
    응답은_400(putProfile(access(1, "OWNER"), body(null, "\"true\"")), DIRECT_MSG);
    DB_두_칸은_이전_값("MIDDLE", true);
  }

  // 7
  @Test
  void 직접생산이_숫자면_400_직접생산_문구이고_DB는_그대로다() throws Exception {
    // Given
    회사에_MIDDLE_true를_넣는다();

    // When / Then
    응답은_400(putProfile(access(1, "OWNER"), body(null, "1")), DIRECT_MSG);
    DB_두_칸은_이전_값("MIDDLE", true);
  }

  // 8
  @Test
  void 업종이_101자이고_규모도_틀리면_업종_문구가_먼저다() throws Exception {
    // Given
    String json =
        "{\"name\":\"새이름건설\",\"industry\":\"" + "가".repeat(101) + "\",\"scale\":\"HUGE\"}";

    // When / Then
    응답은_400(putProfile(access(1, "OWNER"), json), INDUSTRY_MSG);
  }

  // 8
  @Test
  void 규모와_직접생산이_둘_다_틀리면_규모_문구가_먼저다() throws Exception {
    // Given / When / Then
    응답은_400(putProfile(access(1, "OWNER"), body("\"HUGE\"", "\"true\"")), SCALE_MSG);
  }

  // 9
  @Test
  void 구성원이_저장하면_403이고_DB는_그대로다() throws Exception {
    // Given
    회사에_MIDDLE_true를_넣는다();

    // When
    ResultActions result = putProfile(access(2, "MEMBER"), body("\"SMALL\"", null));

    // Then
    result
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
    DB_두_칸은_이전_값("MIDDLE", true);
  }

  // 10
  @Test
  void 예전_5값_코드_MICRO와_MEDIUM은_400_규모_문구이다() throws Exception {
    // Given
    회사에_MIDDLE_true를_넣는다();

    // When / Then
    응답은_400(putProfile(access(1, "OWNER"), body("\"MICRO\"", null)), SCALE_MSG);
    응답은_400(putProfile(access(1, "OWNER"), body("\"MEDIUM\"", null)), SCALE_MSG);
    DB_두_칸은_이전_값("MIDDLE", true);
  }

  // 11
  @Test
  void 직접생산_품목은_앞뒤_공백을_빼고_저장되고_GET에도_온다() throws Exception {
    // Given
    String token = access(1, "OWNER");
    String json =
        "{\"name\":\"새이름건설\",\"directProduction\":true,"
            + "\"directProductionItems\":\"  소프트웨어 개발, 정보시스템 유지관리  \"}";

    // When
    ResultActions put = putProfile(token, json);

    // Then
    put.andExpect(status().isOk())
        .andExpect(jsonPath("$.data.directProductionItems").value("소프트웨어 개발, 정보시스템 유지관리"));
    getProfile(token)
        .andExpect(jsonPath("$.data.directProductionItems").value("소프트웨어 개발, 정보시스템 유지관리"));
    assertThat(companyRow().get("DIRECT_PRODUCTION_ITEMS")).isEqualTo("소프트웨어 개발, 정보시스템 유지관리");
  }

  // 11
  @Test
  void 직접생산_품목이_200자면_저장되고_빈_글이면_null이다() throws Exception {
    // Given
    String token = access(1, "OWNER");

    // When / Then
    putProfile(token, "{\"name\":\"새이름건설\",\"directProductionItems\":\"" + "가".repeat(200) + "\"}")
        .andExpect(status().isOk());
    assertThat(companyRow().get("DIRECT_PRODUCTION_ITEMS")).isEqualTo("가".repeat(200));
    putProfile(token, "{\"name\":\"새이름건설\",\"directProductionItems\":\"   \"}")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.directProductionItems").value(Matchers.nullValue()));
    assertThat(companyRow().get("DIRECT_PRODUCTION_ITEMS")).isNull();
  }

  // 12
  @Test
  void 직접생산_품목이_201자면_400_품목_문구이고_DB는_그대로다() throws Exception {
    // Given
    jdbc.update("UPDATE company SET direct_production_items = '소프트웨어 개발' WHERE id = 10");

    // When / Then
    응답은_400(
        putProfile(
            access(1, "OWNER"),
            "{\"name\":\"새이름건설\",\"directProductionItems\":\"" + "가".repeat(201) + "\"}"),
        ITEMS_MSG);
    assertThat(companyRow().get("DIRECT_PRODUCTION_ITEMS")).isEqualTo("소프트웨어 개발");
  }

  // 12
  @Test
  void 직접생산이_틀리고_품목도_201자면_직접생산_문구가_먼저다() throws Exception {
    // Given
    String json =
        "{\"name\":\"새이름건설\",\"directProduction\":\"true\",\"directProductionItems\":\""
            + "가".repeat(201)
            + "\"}";

    // When / Then
    응답은_400(putProfile(access(1, "OWNER"), json), DIRECT_MSG);
  }
}
