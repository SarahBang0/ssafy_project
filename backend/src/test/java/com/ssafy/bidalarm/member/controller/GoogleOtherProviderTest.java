package com.ssafy.bidalarm.member.controller;

import static com.ssafy.bidalarm.member.controller.GoogleSignupFixtures.counts;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.member.client.GoogleAccount;
import com.ssafy.bidalarm.member.client.GoogleClient;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** FR-USER-10.11 구글 로그인: 같은 이메일 회원이 비밀번호 없이 다른 방법(NAVER)만 가진 경우 (케이스 1~5). */
@SpringBootTest
@AutoConfigureMockMvc
class GoogleOtherProviderTest {

  private static final String CODE = "auth-code-secret-777";
  private static final String NONCE = "nonce-abc";
  private static final String EMAIL = "same@company.com";
  private static final String GOOGLE_SUB = "sub-google-new";

  @MockitoBean GoogleClient googleClient;

  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired JdbcTemplate jdbc;

  @BeforeEach
  void setUp() {
    GoogleSignupFixtures.clean(jdbc);
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    given(googleClient.verify(CODE, NONCE))
        .willReturn(new GoogleAccount(GOOGLE_SUB, EMAIL, "구글이름"));
  }

  @AfterEach
  void tearDown() {
    GoogleSignupFixtures.clean(jdbc);
  }

  private void insertMember(String passwordHash, String status) {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status, withdrawn_on)"
            + " VALUES (1, 10, ?, ?, '홍길동', 'OWNER', ?, ?)",
        EMAIL,
        passwordHash,
        status,
        "INACTIVE".equals(status) ? "2026-12-01" : null);
  }

  private void insertOauth(String provider, String userId) {
    jdbc.update(
        "INSERT INTO member_oauth (member_id, provider, provider_user_id) VALUES (1, ?, ?)",
        provider,
        userId);
  }

  private ResultActions google() throws Exception {
    Map<String, Object> body = new HashMap<>();
    body.put("code", CODE);
    body.put("nonce", NONCE);
    return mockMvc.perform(
        post("/api/auth/google")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(body)));
  }

  private JsonNode json(ResultActions result) throws Exception {
    return objectMapper.readTree(result.andReturn().getResponse().getContentAsString());
  }

  private static List<String> keys(JsonNode node) {
    List<String> keys = new ArrayList<>();
    node.fieldNames().forEachRemaining(keys::add);
    return keys;
  }

  // 1
  @Test
  void 비밀번호_없고_NAVER만_이어진_회원이면_OTHER_PROVIDER와_provider만_내려온다() throws Exception {
    // Given 같은 이메일 ACTIVE 회원, password_hash NULL, NAVER만 이어짐
    insertMember(null, "ACTIVE");
    insertOauth("NAVER", "naver-1");

    // When
    ResultActions result = google();

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true));
    JsonNode data = json(result).get("data");
    assertThat(keys(data)).containsExactlyInAnyOrder("status", "provider");
    assertThat(data.get("status").asText()).isEqualTo("OTHER_PROVIDER");
    assertThat(data.get("provider").asText()).isEqualTo("NAVER");
  }

  // 1
  @Test
  void OTHER_PROVIDER면_쿠키가_없고_네_표_행_수가_그대로다() throws Exception {
    // Given
    insertMember(null, "ACTIVE");
    insertOauth("NAVER", "naver-1");
    Map<String, Integer> before = counts(jdbc);

    // When
    ResultActions result = google();

    // Then
    result.andExpect(status().isOk()).andExpect(header().doesNotExist("Set-Cookie"));
    assertThat(json(result).get("data").get("status").asText()).isEqualTo("OTHER_PROVIDER");
    assertThat(counts(jdbc)).isEqualTo(before);
  }

  // 2 (회귀)
  @Test
  void 비밀번호가_있으면_NAVER가_이어져_있어도_PASSWORD_REQUIRED다() throws Exception {
    // Given
    insertMember("hash", "ACTIVE");
    insertOauth("NAVER", "naver-1");

    // When
    ResultActions result = google();

    // Then
    result.andExpect(status().isOk());
    assertThat(json(result).get("data").get("status").asText()).isEqualTo("PASSWORD_REQUIRED");
  }

  // 3 (회귀)
  @Test
  void 비밀번호_없고_다른_구글_계정과_NAVER가_둘_다_이어졌으면_409_GOOGLE_ACCOUNT_CONFLICT다() throws Exception {
    // Given
    insertMember(null, "ACTIVE");
    insertOauth("GOOGLE", "sub-other-google");
    insertOauth("NAVER", "naver-1");

    // When
    ResultActions result = google();

    // Then
    result
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error.code").value("GOOGLE_ACCOUNT_CONFLICT"));
  }

  // 4 (회귀)
  @Test
  void 비밀번호도_이어진_방법도_없으면_PASSWORD_REQUIRED다() throws Exception {
    // Given
    insertMember(null, "ACTIVE");

    // When
    ResultActions result = google();

    // Then
    result.andExpect(status().isOk());
    assertThat(json(result).get("data").get("status").asText()).isEqualTo("PASSWORD_REQUIRED");
  }

  // 5 (회귀)
  @Test
  void 같은_이메일_회원이_INACTIVE이면_NAVER만_있어도_WITHDRAWN이다() throws Exception {
    // Given
    insertMember(null, "INACTIVE");
    insertOauth("NAVER", "naver-1");

    // When
    ResultActions result = google();

    // Then
    result.andExpect(status().isOk());
    assertThat(json(result).get("data").get("status").asText()).isEqualTo("WITHDRAWN");
  }
}
