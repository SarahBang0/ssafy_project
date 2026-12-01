package com.ssafy.bidalarm.member.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.auth.RefreshTokenProvider;
import jakarta.servlet.http.Cookie;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** FR-USER-01.4 가입 직후 바로 로그인. H2 + 고정 시계(KST 2026-12-01 10:00). */
@SpringBootTest
@AutoConfigureMockMvc
class SignupLoginTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String PASSWORD = "abcd1234";
  private static final String EMAIL = "new@b.com";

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
  @Autowired ObjectMapper objectMapper;
  @Autowired AccessTokenProvider accessTokenProvider;
  @Autowired RefreshTokenProvider refreshTokenProvider;

  @BeforeEach
  void setUp() {
    clean();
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

  private String body(String email, String password) throws Exception {
    Map<String, String> map = new LinkedHashMap<>();
    map.put("email", email);
    map.put("password", password);
    map.put("name", "홍길동");
    map.put("companyName", "가나다건설");
    return objectMapper.writeValueAsString(map);
  }

  private ResultActions signup(String email, String password) throws Exception {
    return mockMvc.perform(
        post("/api/auth/signup")
            .contentType(MediaType.APPLICATION_JSON)
            .content(body(email, password)));
  }

  private ResultActions 유효한_가입() throws Exception {
    return signup(EMAIL, PASSWORD);
  }

  private int refreshCount() {
    return jdbc.queryForObject("SELECT COUNT(*) FROM refresh_token", Integer.class);
  }

  // 1
  @Test
  void 가입하면_201이고_accessToken과_회원_정보를_돌려준다() throws Exception {
    // When
    ResultActions result = 유효한_가입();

    // Then
    result
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
        .andExpect(jsonPath("$.data.member.id").isNumber())
        .andExpect(jsonPath("$.data.member.name").value("홍길동"))
        .andExpect(jsonPath("$.data.member.email").value(EMAIL))
        .andExpect(jsonPath("$.data.member.role").value("OWNER"))
        .andExpect(jsonPath("$.data.member.companyId").isNumber())
        .andExpect(jsonPath("$.data.member.companyName").value("가나다건설"));
  }

  // 2
  @Test
  void accessToken을_풀면_새_회원_새_회사_OWNER가_담겨_있다() throws Exception {
    // When
    String json = 유효한_가입().andReturn().getResponse().getContentAsString();

    // Then
    JsonNode data = objectMapper.readTree(json).path("data");
    long memberId = data.path("member").path("id").asLong();
    long companyId = data.path("member").path("companyId").asLong();
    String accessToken = data.path("accessToken").asText();
    assertThat(accessTokenProvider.parse(accessToken))
        .contains(new AuthMember(memberId, companyId, "OWNER"));
  }

  // 3
  @Test
  void 가입하면_refresh_token_쿠키가_HttpOnly_경로_api_auth_14일로_내려온다() throws Exception {
    // When
    ResultActions result = 유효한_가입();

    // Then
    result
        .andExpect(status().isCreated())
        .andExpect(cookie().exists("refresh_token"))
        .andExpect(cookie().httpOnly("refresh_token", true))
        .andExpect(cookie().path("refresh_token", "/api/auth"))
        .andExpect(cookie().maxAge("refresh_token", 1209600));
    Cookie cookie = result.andReturn().getResponse().getCookie("refresh_token");
    assertThat(cookie.getValue()).isNotBlank();
  }

  // 4
  @Test
  void 가입하면_refresh_token에_쿠키_값의_SHA256_해시와_만료_14일_뒤가_한_행_저장된다() throws Exception {
    // When
    MockHttpServletResponse response = 유효한_가입().andReturn().getResponse();

    // Then
    Cookie cookie = response.getCookie("refresh_token");
    assertThat(cookie).isNotNull();
    long memberId =
        objectMapper.readTree(response.getContentAsString()).at("/data/member/id").asLong();
    List<Map<String, Object>> rows =
        jdbc.queryForList("SELECT member_id, token_hash FROM refresh_token");
    assertThat(rows).hasSize(1);
    assertThat(((Number) rows.get(0).get("member_id")).longValue()).isEqualTo(memberId);
    assertThat(rows.get(0).get("token_hash"))
        .isEqualTo(refreshTokenProvider.hash(cookie.getValue()));
    assertThat(jdbc.queryForObject("SELECT expires_at FROM refresh_token", LocalDateTime.class))
        .isEqualTo(LocalDateTime.of(2026, 12, 15, 10, 0, 0));
  }

  // 5
  @Test
  void 응답_본문에_Refresh_원문과_refreshToken_키가_없다() throws Exception {
    // When
    MockHttpServletResponse response = 유효한_가입().andReturn().getResponse();

    // Then
    Cookie cookie = response.getCookie("refresh_token");
    assertThat(cookie).isNotNull();
    String text = response.getContentAsString();
    assertThat(text).doesNotContain(cookie.getValue());
    assertThat(objectMapper.readTree(text).path("data").has("refreshToken")).isFalse();
  }

  // 6
  @Test
  void 가입_응답의_쿠키로_재발급하면_200이다() throws Exception {
    // Given
    Cookie cookie = 유효한_가입().andReturn().getResponse().getCookie("refresh_token");
    assertThat(cookie).isNotNull();

    // When
    ResultActions result =
        mockMvc.perform(
            post("/api/auth/refresh").cookie(new Cookie("refresh_token", cookie.getValue())));

    // Then
    result.andExpect(status().isOk());
  }

  // 7
  @Test
  void 같은_이메일_비밀번호로_로그인하면_가입_응답과_같은_회원_정보가_온다() throws Exception {
    // Given
    String signupJson = 유효한_가입().andReturn().getResponse().getContentAsString();

    // When
    String loginJson =
        mockMvc
            .perform(
                post("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            Map.of("email", EMAIL, "password", PASSWORD))))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();

    // Then
    JsonNode signupMember = objectMapper.readTree(signupJson).path("data").path("member");
    assertThat(signupMember.isObject()).isTrue();
    assertThat(objectMapper.readTree(loginJson).path("data").path("member"))
        .isEqualTo(signupMember);
  }

  // 8
  @Test
  void 이미_있는_이메일이면_409이고_쿠키_없이_refresh_token_행도_없다() throws Exception {
    // Given
    유효한_가입();
    jdbc.update("DELETE FROM refresh_token");

    // When
    ResultActions result = signup(EMAIL, PASSWORD);

    // Then
    result.andExpect(status().isConflict()).andExpect(header().doesNotExist("Set-Cookie"));
    assertThat(refreshCount()).isZero();
  }

  // 9
  @Test
  void 비밀번호_규칙을_어기면_400이고_쿠키_없이_refresh_token_행도_없다() throws Exception {
    // When
    ResultActions result = signup(EMAIL, "abcdefgh");

    // Then
    result.andExpect(status().isBadRequest()).andExpect(header().doesNotExist("Set-Cookie"));
    assertThat(refreshCount()).isZero();
  }
}
