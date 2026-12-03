package com.ssafy.bidalarm.admin.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

/** FR-ADMIN-01.3 관리자 전용 조회 API. H2 + MockMvc, 실제 JWT·서비스·매퍼. */
@SpringBootTest
@AutoConfigureMockMvc
class CollectLogListApiTest {

  private static final String URL = "/api/admin/collect-logs";
  private static final String PASSWORD = "abcd1234";
  private static final String SECRET_MESSAGE = "비밀오류글-노출금지";

  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired JdbcTemplate jdbc;
  @Autowired PasswordEncoder passwordEncoder;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    // 1: 관리자(역할 MEMBER), 2: 관리자가 아닌 대표(OWNER), 3: 탈퇴시킬 관리자
    insertMember(1, "admin@a.com", "MEMBER");
    insertMember(2, "owner@a.com", "OWNER");
    insertMember(3, "gone@a.com", "MEMBER");
    jdbc.update("UPDATE member SET admin = TRUE WHERE id IN (1, 3)");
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

  private void insertMember(long id, String email, String role) {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (?, 10, ?, ?, '이름', ?, 'ACTIVE')",
        id,
        email,
        passwordEncoder.encode(PASSWORD),
        role);
  }

  private String tokenOf(String email) throws Exception {
    Map<String, String> body = new LinkedHashMap<>();
    body.put("email", email);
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

  private ResultActions call(String token) throws Exception {
    return mockMvc.perform(get(URL).header("Authorization", "Bearer " + token));
  }

  private ResultActions call(String token, String key, String value) throws Exception {
    return mockMvc.perform(get(URL).header("Authorization", "Bearer " + token).param(key, value));
  }

  private void insertLog(
      String jobType, String status, String startedAt, String finishedAt, String message) {
    jdbc.update(
        "INSERT INTO collect_log (job_type, range_start, range_end, status, inserted_count,"
            + " updated_count, failed_count, retry_count, error_code, error_message, started_at,"
            + " finished_at) VALUES (?, '2026-12-03 10:00:00', '2026-12-03 12:00:00', ?, 0, 0, 0,"
            + " 0, '22', ?, ?, ?)",
        jobType,
        status,
        message,
        startedAt,
        finishedAt);
  }

  private void insertOneFailedLog() {
    insertLog("BID", "FAILED", "2026-12-03 12:00:03", "2026-12-03 12:00:05", SECRET_MESSAGE);
  }

  private void 응답은_코드_와_data_null(ResultActions r, int httpStatus, String code) throws Exception {
    r.andExpect(status().is(httpStatus))
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.data").doesNotExist())
        .andExpect(jsonPath("$.error.code").value(code));
  }

  // 1
  @Test
  void 관리자가_부르면_수용_기준_모양_그대로_200이_온다() throws Exception {
    // Given
    insertLog("BID", "FAILED", "2026-12-03 12:00:03", "2026-12-03 12:00:05", "(예시) 한도 초과");
    jdbc.update("UPDATE collect_log SET id = 42");
    String token = tokenOf("admin@a.com");

    // When
    ResultActions result = call(token);

    // Then
    String expected =
        "{\"success\":true,\"data\":{\"items\":[{\"id\":42,\"jobType\":\"BID\","
            + "\"status\":\"FAILED\",\"rangeStart\":\"2026-12-03T10:00:00+09:00\","
            + "\"rangeEnd\":\"2026-12-03T12:00:00+09:00\",\"insertedCount\":0,"
            + "\"updatedCount\":0,\"failedCount\":0,\"retryCount\":0,\"errorCode\":\"22\","
            + "\"errorMessage\":\"(예시) 한도 초과\","
            + "\"startedAt\":\"2026-12-03T12:00:03+09:00\","
            + "\"finishedAt\":\"2026-12-03T12:00:05+09:00\",\"durationSeconds\":2}],"
            + "\"page\":1,\"size\":20,\"totalCount\":1},\"error\":null}";
    String body = result.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    assertThat(objectMapper.readTree(body)).isEqualTo(objectMapper.readTree(expected));
  }

  // 2 (회귀 보호)
  @Test
  void 토큰이_없거나_잘못되면_401이다() throws Exception {
    // Given 이력 1건
    insertOneFailedLog();

    // When / Then 토큰 없음
    응답은_코드_와_data_null(mockMvc.perform(get(URL)), 401, "UNAUTHORIZED");
    // 잘못된 토큰
    응답은_코드_와_data_null(call("not-a-token"), 401, "UNAUTHORIZED");
  }

  // 3
  @Test
  void 관리자가_아닌_대표는_403이고_이력_내용이_응답에_없다() throws Exception {
    // Given
    insertOneFailedLog();
    String token = tokenOf("owner@a.com");

    // When
    ResultActions result = call(token);

    // Then
    응답은_코드_와_data_null(result, 403, "FORBIDDEN");
    String body = result.andReturn().getResponse().getContentAsString();
    assertThat(body).doesNotContain(SECRET_MESSAGE);
  }

  // 4
  @Test
  void 관리자_지정이_DB에서_해제되면_같은_토큰으로_403이다() throws Exception {
    // Given 관리자로 200을 받음
    insertOneFailedLog();
    String token = tokenOf("admin@a.com");
    call(token).andExpect(status().isOk());
    jdbc.update("UPDATE member SET admin = FALSE WHERE id = 1");

    // When
    ResultActions result = call(token);

    // Then
    응답은_코드_와_data_null(result, 403, "FORBIDDEN");
  }

  // 4
  @Test
  void 탈퇴한_관리자의_남은_토큰은_401이다() throws Exception {
    // Given 관리자로 200을 받은 뒤 탈퇴(status INACTIVE)
    insertOneFailedLog();
    String token = tokenOf("gone@a.com");
    call(token).andExpect(status().isOk());
    jdbc.update("UPDATE member SET status = 'INACTIVE' WHERE id = 3");

    // When
    ResultActions result = call(token);

    // Then
    응답은_코드_와_data_null(result, 401, "UNAUTHORIZED");
  }

  // 5
  @Test
  void 네_쿼리가_모두_빈_값이면_기본값으로_20건을_준다() throws Exception {
    // Given 21건
    for (int i = 0; i < 21; i++) {
      insertLog(
          "BID",
          "SUCCESS",
          String.format("2026-12-03 %02d:00:00", i),
          String.format("2026-12-03 %02d:00:05", i),
          null);
    }
    String token = tokenOf("admin@a.com");

    // When
    ResultActions result =
        mockMvc.perform(
            get(URL)
                .header("Authorization", "Bearer " + token)
                .param("page", "")
                .param("size", "")
                .param("jobType", "")
                .param("status", ""));

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items.length()").value(20))
        .andExpect(jsonPath("$.data.page").value(1))
        .andExpect(jsonPath("$.data.size").value(20))
        .andExpect(jsonPath("$.data.totalCount").value(21));
  }

  // 6
  @Test
  void 종류와_상태로_거르고_page_size를_적용한다() throws Exception {
    // Given 종류·상태가 섞인 이력 (거르면 BID+FAILED 두 건, 최신순 b1 다음 b0)
    insertLog("BID", "FAILED", "2026-12-03 01:00:00", "2026-12-03 01:00:05", "b0");
    insertLog("BID", "FAILED", "2026-12-03 02:00:00", "2026-12-03 02:00:05", "b1");
    insertLog("BID", "SUCCESS", "2026-12-03 03:00:00", "2026-12-03 03:00:05", "s");
    insertLog("PRE_SPEC", "FAILED", "2026-12-03 04:00:00", "2026-12-03 04:00:05", "p");
    String token = tokenOf("admin@a.com");

    // When
    ResultActions result =
        mockMvc.perform(
            get(URL)
                .header("Authorization", "Bearer " + token)
                .param("jobType", "BID")
                .param("status", "FAILED")
                .param("page", "2")
                .param("size", "1"));

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items.length()").value(1))
        .andExpect(jsonPath("$.data.items[0].errorMessage").value("b0"))
        .andExpect(jsonPath("$.data.page").value(2))
        .andExpect(jsonPath("$.data.size").value(1))
        .andExpect(jsonPath("$.data.totalCount").value(2));
  }

  // 6
  @Test
  void size가_상한_100이면_200이다() throws Exception {
    // Given
    String token = tokenOf("admin@a.com");

    // When / Then
    call(token, "size", "100").andExpect(status().isOk());
  }

  static Stream<Arguments> 잘못된_값() {
    return Stream.of(
        Arguments.of("page", "0"),
        Arguments.of("size", "0"),
        Arguments.of("size", "101"),
        Arguments.of("page", "a"),
        Arguments.of("size", "a"),
        Arguments.of("jobType", "bid"),
        Arguments.of("jobType", " BID"),
        Arguments.of("status", "FAILED "),
        Arguments.of("status", "DONE"));
  }

  // 7
  @ParameterizedTest(name = "관리자가 {0}={1}를 보내면 400이다")
  @MethodSource("잘못된_값")
  void 관리자가_잘못된_값을_보내면_400_INVALID_INPUT이다(String key, String value) throws Exception {
    // Given
    String token = tokenOf("admin@a.com");

    // When
    ResultActions result = call(token, key, value);

    // Then
    응답은_코드_와_data_null(result, 400, "INVALID_INPUT");
  }

  static Stream<Arguments> 비관리자_잘못된_값() {
    return Stream.of(
        Arguments.of("size", "101", 403),
        Arguments.of("jobType", "bid", 403),
        Arguments.of("page", "a", 400));
  }

  // 8
  @ParameterizedTest(name = "관리자가 아니면 {0}={1}는 {2}이다")
  @MethodSource("비관리자_잘못된_값")
  void 관리자가_아니면_값이_틀려도_403이고_숫자가_아니면_400이다(String key, String value, int httpStatus)
      throws Exception {
    // Given
    String token = tokenOf("owner@a.com");

    // When
    ResultActions result = call(token, key, value);

    // Then
    result.andExpect(status().is(httpStatus)).andExpect(jsonPath("$.data").doesNotExist());
    JsonNode body = objectMapper.readTree(result.andReturn().getResponse().getContentAsString());
    assertThat(body.path("error").path("code").asText())
        .isEqualTo(httpStatus == 403 ? "FORBIDDEN" : "INVALID_INPUT");
  }
}
