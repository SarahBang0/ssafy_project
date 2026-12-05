package com.ssafy.bidalarm.member.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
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

/** FR-USER-05.2 내 정보 수정(이름만) API. H2 + 고정 시계(KST 2026-12-01 10:00). */
@SpringBootTest
@AutoConfigureMockMvc
class MemberUpdateNameTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String PASSWORD = "abcd1234";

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
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    jdbc.update("INSERT INTO company (id, name) VALUES (20, '라마바설비')");
    insertMember(1, 10, "kim@a.com", "김철수", "OWNER", "ACTIVE");
    insertMember(2, 20, "lee@b.com", "이영희", "OWNER", "ACTIVE");
    insertMember(3, 10, "gone@a.com", "탈퇴자", "OWNER", "INACTIVE");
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
        passwordEncoder.encode(PASSWORD),
        name,
        role,
        status);
  }

  private String access(long memberId, long companyId) {
    return accessTokenProvider.issue(memberId, companyId, "OWNER").token();
  }

  private ResultActions me(String accessToken) throws Exception {
    return mockMvc.perform(get("/api/members/me").header("Authorization", "Bearer " + accessToken));
  }

  private ResultActions patchMe(String accessToken, String json) throws Exception {
    return mockMvc.perform(
        patch("/api/members/me")
            .header("Authorization", "Bearer " + accessToken)
            .contentType(MediaType.APPLICATION_JSON)
            .content(json));
  }

  private String nameJson(String name) throws Exception {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("name", name);
    return objectMapper.writeValueAsString(body);
  }

  private String dbName(long id) {
    return jdbc.queryForObject("SELECT name FROM member WHERE id = ?", String.class, id);
  }

  private void 응답은_400_이름_메시지(ResultActions r) throws Exception {
    r.andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"))
        .andExpect(jsonPath("$.error.message").value("이름은 1~50자로 입력해 주세요"));
  }

  private void 응답은_401_UNAUTHORIZED(ResultActions r) throws Exception {
    r.andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
  }

  // 1
  @Test
  void 이름을_바꾸면_200이고_05_1_모양으로_새_이름이_오고_DB가_바뀌며_다른_회원은_그대로다() throws Exception {
    // Given 김철수의 Access
    String token = access(1, 10);

    // When
    ResultActions result = patchMe(token, nameJson("홍길순"));

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.id").value(1))
        .andExpect(jsonPath("$.data.name").value("홍길순"))
        .andExpect(jsonPath("$.data.email").value("kim@a.com"))
        .andExpect(jsonPath("$.data.role").value("OWNER"))
        .andExpect(jsonPath("$.data.companyId").value(10))
        .andExpect(jsonPath("$.data.companyName").value("가나다건설"));
    assertThat(dbName(1)).isEqualTo("홍길순");
    assertThat(dbName(2)).isEqualTo("이영희");
  }

  // 2
  @Test
  void 앞_전각공백_뒤_반각공백은_잘라서_저장한다() throws Exception {
    // Given
    String token = access(1, 10);

    // When 앞 전각 공백(U+3000), 뒤 반각 공백
    ResultActions result = patchMe(token, nameJson("　홍길순 "));

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.data.name").value("홍길순"));
    assertThat(dbName(1)).isEqualTo("홍길순");
  }

  // 3
  @Test
  void 한글_50자_이름은_그대로_저장한다() throws Exception {
    // Given
    String token = access(1, 10);
    String name50 = "가".repeat(50);

    // When
    ResultActions result = patchMe(token, nameJson(name50));

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.data.name").value(name50));
    assertThat(dbName(1)).isEqualTo(name50);
  }

  // 4 (null, 빈 값, 공백뿐)
  @ParameterizedTest
  @NullSource
  @ValueSource(strings = {"", "   "})
  void 이름이_null_빈값_공백뿐이면_400이고_DB는_그대로다(String name) throws Exception {
    // Given
    String token = access(1, 10);

    // When
    ResultActions result = patchMe(token, nameJson(name));

    // Then
    응답은_400_이름_메시지(result);
    assertThat(dbName(1)).isEqualTo("김철수");
  }

  // 4 (51자)
  @Test
  void 이름이_51자면_400이고_DB는_그대로다() throws Exception {
    // Given
    String token = access(1, 10);

    // When
    ResultActions result = patchMe(token, nameJson("가".repeat(51)));

    // Then
    응답은_400_이름_메시지(result);
    assertThat(dbName(1)).isEqualTo("김철수");
  }

  // 5
  @Test
  void 본문이_빈_객체면_이름_메시지로_400이고_DB는_그대로다() throws Exception {
    // Given
    String token = access(1, 10);

    // When
    ResultActions result = patchMe(token, "{}");

    // Then
    응답은_400_이름_메시지(result);
    assertThat(dbName(1)).isEqualTo("김철수");
  }

  // 6
  @Test
  void 본문이_없으면_일반_400이고_DB는_그대로다() throws Exception {
    // Given
    String token = access(1, 10);

    // When 본문 없음
    ResultActions result =
        mockMvc.perform(
            patch("/api/members/me")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON));

    // Then
    result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"))
        .andExpect(jsonPath("$.error.message").value("요청 값이 올바르지 않습니다."));
    assertThat(dbName(1)).isEqualTo("김철수");
  }

  // 7
  @Test
  void 다른_필드를_함께_보내도_이름만_바뀌고_나머지는_DB_그대로다() throws Exception {
    // Given
    String token = access(1, 10);
    String json =
        "{\"name\":\"홍길순\",\"email\":\"x@y.com\",\"role\":\"MEMBER\","
            + "\"companyId\":20,\"status\":\"INACTIVE\"}";

    // When
    ResultActions result = patchMe(token, json);

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.data.name").value("홍길순"));
    Map<String, Object> row =
        jdbc.queryForMap("SELECT name, email, role, company_id, status FROM member WHERE id = 1");
    assertThat(row.get("NAME")).isEqualTo("홍길순");
    assertThat(row.get("EMAIL")).isEqualTo("kim@a.com");
    assertThat(row.get("ROLE")).isEqualTo("OWNER");
    assertThat(((Number) row.get("COMPANY_ID")).longValue()).isEqualTo(10L);
    assertThat(row.get("STATUS")).isEqualTo("ACTIVE");
  }

  // 8
  @ParameterizedTest
  @ValueSource(strings = {"새이름", ""})
  void 탈퇴한_회원은_이름이_유효하든_아니든_401이고_DB는_그대로다(String name) throws Exception {
    // Given 탈퇴(INACTIVE) 회원 3의 유효한 Access
    String token = access(3, 10);

    // When / Then
    응답은_401_UNAUTHORIZED(patchMe(token, nameJson(name)));
    assertThat(dbName(3)).isEqualTo("탈퇴자");
  }

  // 9
  @Test
  void 이름을_바꾼_뒤_조회하면_새_이름이_온다() throws Exception {
    // Given 이름을 바꾼 김철수 (PATCH 응답 상태와 무관하게 조회 결과만 검증)
    String token = access(1, 10);
    patchMe(token, nameJson("홍길순"));

    // When
    ResultActions result = me(token);

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.data.name").value("홍길순"));
  }

  // 10 (회귀 보호)
  @Test
  void Authorization_헤더가_없으면_401이다() throws Exception {
    // When / Then
    응답은_401_UNAUTHORIZED(
        mockMvc.perform(
            patch("/api/members/me")
                .contentType(MediaType.APPLICATION_JSON)
                .content(nameJson("홍길순"))));
  }
}
