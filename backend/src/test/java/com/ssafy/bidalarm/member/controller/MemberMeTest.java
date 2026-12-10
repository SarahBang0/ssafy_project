package com.ssafy.bidalarm.member.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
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

/** FR-USER-05.1 내 정보 조회 API. H2 + 고정 시계(KST 2026-12-01 10:00). */
@SpringBootTest
@AutoConfigureMockMvc
class MemberMeTest {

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

  @Value("${auth.jwt.secret}")
  String secret;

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

  private void 응답은_401_UNAUTHORIZED(ResultActions r) throws Exception {
    r.andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
  }

  // 1
  @Test
  void ACTIVE_회원이_조회하면_200이고_본인_정보가_온다() throws Exception {
    // Given 김철수(ACTIVE, OWNER, 가나다건설)의 Access
    String token = access(1, 10);

    // When
    ResultActions result = me(token);

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.id").value(1))
        .andExpect(jsonPath("$.data.name").value("김철수"))
        .andExpect(jsonPath("$.data.email").value("kim@a.com"))
        .andExpect(jsonPath("$.data.role").value("OWNER"))
        .andExpect(jsonPath("$.data.companyId").value(10))
        .andExpect(jsonPath("$.data.companyName").value("가나다건설"));
  }

  // 2 (FR-USER-07.1: memberType 추가로 9개)
  @Test
  void 응답_data의_키는_정확히_9개이고_passwordHash와_status가_없다() throws Exception {
    // Given
    String token = access(1, 10);

    // When
    String json = me(token).andReturn().getResponse().getContentAsString();

    // Then
    JsonNode data = objectMapper.readTree(json).path("data");
    List<String> keys = new ArrayList<>();
    data.fieldNames().forEachRemaining(keys::add);
    assertThat(keys)
        .containsExactlyInAnyOrder(
            "id",
            "name",
            "email",
            "role",
            "companyId",
            "companyName",
            "admin",
            "hasPassword",
            "memberType");
    assertThat(data.has("passwordHash")).isFalse();
    assertThat(data.has("status")).isFalse();
  }

  // 3
  @Test
  void 다른_회원이_있어도_Access_주인의_정보만_온다() throws Exception {
    // Given 회원 A(1), B(2) 중 B의 Access
    String tokenB = access(2, 20);

    // When
    ResultActions result = me(tokenB);

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.id").value(2))
        .andExpect(jsonPath("$.data.email").value("lee@b.com"))
        .andExpect(jsonPath("$.data.companyName").value("라마바설비"));
  }

  // 4
  @Test
  void 로그인_응답의_member와_내_정보_조회_data가_같다() throws Exception {
    // Given 로그인한 김철수
    Map<String, String> body = new LinkedHashMap<>();
    body.put("email", "kim@a.com");
    body.put("password", PASSWORD);
    String loginJson =
        mockMvc
            .perform(
                post("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(body)))
            .andReturn()
            .getResponse()
            .getContentAsString();
    JsonNode login = objectMapper.readTree(loginJson).path("data");

    // When 그 Access로 조회
    String meJson =
        me(login.path("accessToken").asText()).andReturn().getResponse().getContentAsString();

    // Then hasPassword(FR-USER-10.5)·memberType(FR-USER-07.1)은 내 정보에만 있다. 나머지 키는 로그인 member와 같다
    com.fasterxml.jackson.databind.node.ObjectNode meData =
        ((com.fasterxml.jackson.databind.node.ObjectNode)
                objectMapper.readTree(meJson).path("data"))
            .deepCopy();
    meData.remove("hasPassword");
    meData.remove("memberType");
    assertThat(meData).isEqualTo(login.path("member"));
  }

  // 5
  @Test
  void Access가_유효해도_INACTIVE_회원이면_401이다() throws Exception {
    // Given 탈퇴(INACTIVE) 회원 3의 유효한 Access
    String token = access(3, 10);

    // When / Then
    응답은_401_UNAUTHORIZED(me(token));
  }

  // 6
  @Test
  void Access가_유효해도_회원이_DB에_없으면_401이다() throws Exception {
    // Given DB에 없는 회원 id 99
    String token = access(99, 10);

    // When / Then
    응답은_401_UNAUTHORIZED(me(token));
  }

  // 7 (회귀 보호)
  @Test
  void Authorization_헤더가_없으면_401이다() throws Exception {
    // When / Then
    응답은_401_UNAUTHORIZED(mockMvc.perform(get("/api/members/me")));
  }

  // 8 (회귀 보호)
  @Test
  void 만료된_Access면_401이다() throws Exception {
    // Given 09:30 발급 → 10:00 정각 만료된 Access
    Clock at0930 = Clock.fixed(Instant.parse("2026-12-01T00:30:00Z"), KST);
    String expired = new AccessTokenProvider(secret, at0930).issue(1L, 10L, "OWNER").token();

    // When / Then
    응답은_401_UNAUTHORIZED(me(expired));
  }
}
