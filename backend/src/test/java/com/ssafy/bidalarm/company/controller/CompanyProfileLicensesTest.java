package com.ssafy.bidalarm.company.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** FR-USER-03.8 면허 저장·조회 API (저장·교체·검사 순서·구성원·다른 데이터). */
@SpringBootTest
@AutoConfigureMockMvc
class CompanyProfileLicensesTest {

  private static final String PATH = "/api/companies/me";
  // company/licenses.json에서 확인한 이름
  private static final String NAME_1468 = "소프트웨어사업자(컴퓨터관련서비스사업)";
  private static final String NAME_0036 = "정보통신공사업";
  private static final String NAME_0005 = "조경공사업";
  private static final String NAME_0037 = "전기공사업";

  // 코드 순서(0036 < 1468)와 다르게 1468을 먼저 보낸다. 0036은 이름 없이, 1468은 엉뚱한 이름으로
  private static final String LICENSES_1 =
      "[{\"code\":\"1468\",\"name\":\"엉뚱한 이름\"},{\"code\":\"0036\"}]";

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
    insertMember(1, 10, "kim@a.com", "김철수", "OWNER");
    insertMember(4, 10, "park@a.com", "박구성", "MEMBER");
    jdbc.update(
        "INSERT INTO company_keyword (id, company_id, type, keyword) VALUES (101, 10, 'INCLUDE',"
            + " '클라우드')");
    jdbc.update(
        "INSERT INTO company_category (id, company_id, category_name) VALUES (201, 10, '정보통신')");
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM company_license");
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

  private void insertLicense(long id, long companyId, String code, String name) {
    jdbc.update(
        "INSERT INTO company_license (id, company_id, license_code, license_name)"
            + " VALUES (?, ?, ?, ?)",
        id,
        companyId,
        code,
        name);
  }

  /** 회사 10에 예전 면허 0005·0037. */
  private void 예전_면허_둘을_넣는다() {
    insertLicense(301, 10, "0005", NAME_0005);
    insertLicense(302, 10, "0037", NAME_0037);
  }

  private String access(long memberId, long companyId, String role) {
    return accessTokenProvider.issue(memberId, companyId, role).token();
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

  private static String body(String licensesJson) {
    return "{\"name\":\"새이름건설\",\"licenses\":" + licensesJson + "}";
  }

  /** company_license를 id 순으로 "코드|이름" 글로 읽는다. */
  private List<String> licenses(long companyId) {
    return jdbc.queryForList(
        "SELECT license_code || '|' || license_name FROM company_license WHERE company_id = ?"
            + " ORDER BY id",
        String.class,
        companyId);
  }

  private JsonNode data(ResultActions r) throws Exception {
    return objectMapper.readTree(r.andReturn().getResponse().getContentAsString()).path("data");
  }

  private void 면허_목록은(JsonNode licenses, String... codeNamePairs) {
    assertThat(licenses.isArray()).isTrue();
    assertThat(licenses).hasSize(codeNamePairs.length / 2);
    for (int i = 0; i < codeNamePairs.length; i += 2) {
      JsonNode item = licenses.get(i / 2);
      assertThat(item.path("code").asText()).isEqualTo(codeNamePairs[i]);
      assertThat(item.path("name").asText()).isEqualTo(codeNamePairs[i + 1]);
    }
  }

  private void 응답은_400_INVALID_INPUT(ResultActions r, String message) throws Exception {
    r.andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"))
        .andExpect(jsonPath("$.error.message").value(message));
  }

  // 1
  @Test
  void 면허를_보낸_순서대로_저장하고_이름은_서버_목록의_이름이다() throws Exception {
    // Given 면허 없는 회사 10의 대표
    // When
    ResultActions result = putProfile(access(1, 10, "OWNER"), body(LICENSES_1));

    // Then
    result.andExpect(status().isOk());
    면허_목록은(data(result).path("licenses"), "1468", NAME_1468, "0036", NAME_0036);
    assertThat(licenses(10)).containsExactly("1468|" + NAME_1468, "0036|" + NAME_0036);
  }

  // 1
  @Test
  void 저장_뒤_대표_GET의_면허는_저장한_순서와_이름이다() throws Exception {
    // Given
    String token = access(1, 10, "OWNER");
    putProfile(token, body(LICENSES_1)).andExpect(status().isOk());

    // When
    ResultActions result = getProfile(token);

    // Then
    result.andExpect(status().isOk());
    면허_목록은(data(result).path("licenses"), "1468", NAME_1468, "0036", NAME_0036);
  }

  // 1
  @Test
  void 저장_뒤_구성원_GET의_면허도_같다() throws Exception {
    // Given
    putProfile(access(1, 10, "OWNER"), body(LICENSES_1)).andExpect(status().isOk());

    // When
    ResultActions result = getProfile(access(4, 10, "MEMBER"));

    // Then
    result.andExpect(status().isOk());
    면허_목록은(data(result).path("licenses"), "1468", NAME_1468, "0036", NAME_0036);
  }

  // 2
  @Test
  void 다른_목록으로_저장하면_예전_면허는_지워진다() throws Exception {
    // Given 예전 면허 0005·0037
    예전_면허_둘을_넣는다();

    // When
    ResultActions result = putProfile(access(1, 10, "OWNER"), body(LICENSES_1));

    // Then
    result.andExpect(status().isOk());
    면허_목록은(data(result).path("licenses"), "1468", NAME_1468, "0036", NAME_0036);
    assertThat(licenses(10)).containsExactly("1468|" + NAME_1468, "0036|" + NAME_0036);
  }

  // 2
  @Test
  void 같은_요청을_두_번_보내도_결과가_같다() throws Exception {
    // Given 예전 면허가 있고 한 번 저장함
    예전_면허_둘을_넣는다();
    String token = access(1, 10, "OWNER");
    JsonNode first = data(putProfile(token, body(LICENSES_1)));

    // When
    ResultActions second = putProfile(token, body(LICENSES_1));

    // Then
    second.andExpect(status().isOk());
    assertThat(data(second)).isEqualTo(first);
    면허_목록은(data(second).path("licenses"), "1468", NAME_1468, "0036", NAME_0036);
    assertThat(licenses(10)).containsExactly("1468|" + NAME_1468, "0036|" + NAME_0036);
  }

  // 3
  @Test
  void licenses가_빈_배열이면_면허가_모두_지워지고_빈_배열이다() throws Exception {
    // Given
    예전_면허_둘을_넣는다();

    // When
    ResultActions result = putProfile(access(1, 10, "OWNER"), body("[]"));

    // Then
    result.andExpect(status().isOk());
    assertThat(data(result).path("licenses").isArray()).isTrue();
    assertThat(data(result).path("licenses")).isEmpty();
    assertThat(licenses(10)).isEmpty();
  }

  // 3
  @Test
  void licenses_칸이_없으면_면허가_모두_지워지고_빈_배열이다() throws Exception {
    // Given
    예전_면허_둘을_넣는다();

    // When
    ResultActions result = putProfile(access(1, 10, "OWNER"), "{\"name\":\"새이름건설\"}");

    // Then
    result.andExpect(status().isOk());
    assertThat(data(result).path("licenses").isArray()).isTrue();
    assertThat(data(result).path("licenses")).isEmpty();
    assertThat(licenses(10)).isEmpty();
  }

  // 3
  @Test
  void licenses가_null이면_면허가_모두_지워지고_빈_배열이다() throws Exception {
    // Given
    예전_면허_둘을_넣는다();

    // When
    ResultActions result = putProfile(access(1, 10, "OWNER"), body("null"));

    // Then
    result.andExpect(status().isOk());
    assertThat(data(result).path("licenses").isArray()).isTrue();
    assertThat(data(result).path("licenses")).isEmpty();
    assertThat(licenses(10)).isEmpty();
  }

  // 4
  @Test
  void 이름이_100자보다_긴_면허도_이름_전체가_응답과_DB에_들어간다() throws Exception {
    // Given 서버 목록 파일의 7457 이름 (104자)
    String longName = nameInFile("7457");
    assertThat(longName.codePointCount(0, longName.length())).isGreaterThan(100);

    // When
    ResultActions result = putProfile(access(1, 10, "OWNER"), body("[{\"code\":\"7457\"}]"));

    // Then
    result.andExpect(status().isOk());
    면허_목록은(data(result).path("licenses"), "7457", longName);
    assertThat(licenses(10)).containsExactly("7457|" + longName);
  }

  private String nameInFile(String code) throws Exception {
    try (InputStream in = new ClassPathResource("company/licenses.json").getInputStream()) {
      for (JsonNode item : objectMapper.readTree(in)) {
        if (code.equals(item.path("code").asText())) {
          return item.path("name").asText();
        }
      }
    }
    throw new IllegalStateException("목록 파일에 " + code + " 없음");
  }

  // 5
  @Test
  void 업종과_면허가_모두_틀리면_업종_문구가_먼저다() throws Exception {
    // Given 업종 101자 + 목록에 없는 면허
    String json =
        "{\"name\":\"새이름건설\",\"industry\":\""
            + "가".repeat(101)
            + "\",\"licenses\":[{\"code\":\"ABCD\"}]}";

    // When
    ResultActions result = putProfile(access(1, 10, "OWNER"), json);

    // Then
    응답은_400_INVALID_INPUT(result, "업종은 100자까지 입력할 수 있어요");
  }

  // 6
  @Test
  void 면허만_목록에_없으면_400_면허_문구이고_회사_4칸과_면허는_그대로다() throws Exception {
    // Given 예전 면허가 있고, 4칸은 이전과 모두 다른 값, 면허만 목록에 없음
    예전_면허_둘을_넣는다();
    String json =
        "{\"name\":\"새이름건설\",\"businessNo\":\"123-45-67890\",\"region\":\"경기도 수원시\","
            + "\"industry\":\"소프트웨어 개발\",\"licenses\":[{\"code\":\"1468\"},{\"code\":\"ABCD\"}]}";

    // When
    ResultActions result = putProfile(access(1, 10, "OWNER"), json);

    // Then
    응답은_400_INVALID_INPUT(result, "면허는 목록에서 골라 주세요");
    Map<String, Object> row =
        jdbc.queryForMap("SELECT name, business_no, region, industry FROM company WHERE id = 10");
    assertThat(row.get("NAME")).isEqualTo("가나다건설");
    assertThat(row.get("BUSINESS_NO")).isEqualTo("1111111111");
    assertThat(row.get("REGION")).isEqualTo("부산광역시");
    assertThat(row.get("INDUSTRY")).isEqualTo("설비 공사");
    assertThat(licenses(10)).containsExactly("0005|" + NAME_0005, "0037|" + NAME_0037);
  }

  // 9
  @Test
  void 구성원이_저장하면_403이고_면허는_그대로다() throws Exception {
    // Given 예전 면허가 있는 회사의 구성원 박구성
    예전_면허_둘을_넣는다();

    // When
    ResultActions result = putProfile(access(4, 10, "MEMBER"), body(LICENSES_1));

    // Then
    result
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
    assertThat(licenses(10)).containsExactly("0005|" + NAME_0005, "0037|" + NAME_0037);
  }

  // 10
  @Test
  void 저장해도_다른_회사_면허와_우리_회사_키워드_분류는_그대로다() throws Exception {
    // Given 회사 10에 예전 면허, 회사 20에도 면허
    예전_면허_둘을_넣는다();
    insertLicense(401, 20, "0036", NAME_0036);

    // When
    putProfile(access(1, 10, "OWNER"), body(LICENSES_1)).andExpect(status().isOk());

    // Then
    assertThat(licenses(10)).containsExactly("1468|" + NAME_1468, "0036|" + NAME_0036);
    assertThat(licenses(20)).containsExactly("0036|" + NAME_0036);
    assertThat(
            jdbc.queryForList(
                "SELECT keyword FROM company_keyword WHERE company_id = 10", String.class))
        .containsExactly("클라우드");
    assertThat(
            jdbc.queryForList(
                "SELECT category_name FROM company_category WHERE company_id = 10", String.class))
        .containsExactly("정보통신");
  }
}
