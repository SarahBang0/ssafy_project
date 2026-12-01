package com.ssafy.bidalarm.member.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.auth.RefreshTokenProvider;
import jakarta.servlet.http.Cookie;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** FR-USER-02.2 로그인 API. H2 + 고정 시계(KST 2026-12-01 10:00) + matches 횟수를 세는 PasswordEncoder. */
@SpringBootTest
@AutoConfigureMockMvc
class AuthLoginTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String PASSWORD = "Passw0rd!";
  private static final String INVALID_CREDENTIALS_MESSAGE = "이메일 또는 비밀번호가 맞지 않아요";

  /** BCrypt를 감싸 matches 호출 횟수를 센다 (Mockito 대신). */
  static class CountingPasswordEncoder implements PasswordEncoder {
    private final BCryptPasswordEncoder delegate = new BCryptPasswordEncoder();
    final AtomicInteger matchesCalls = new AtomicInteger();

    @Override
    public String encode(CharSequence rawPassword) {
      return delegate.encode(rawPassword);
    }

    @Override
    public boolean matches(CharSequence rawPassword, String encodedPassword) {
      matchesCalls.incrementAndGet();
      return delegate.matches(rawPassword, encodedPassword);
    }
  }

  @TestConfiguration
  static class TestBeans {
    @Bean
    @Primary
    Clock fixedClock() {
      return Clock.fixed(Instant.parse("2026-12-01T01:00:00Z"), KST);
    }

    @Bean
    @Primary
    CountingPasswordEncoder countingPasswordEncoder() {
      return new CountingPasswordEncoder();
    }
  }

  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired JdbcTemplate jdbc;
  @Autowired AccessTokenProvider accessTokenProvider;
  @Autowired RefreshTokenProvider refreshTokenProvider;
  @Autowired CountingPasswordEncoder encoder;

  @BeforeEach
  void setUp() {
    clean();
    String hash = encoder.encode(PASSWORD);
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    insertMember(1, "name@company.com", hash, "ACTIVE");
    insertMember(2, "gone@company.com", hash, "INACTIVE");
    encoder.matchesCalls.set(0);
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

  private void insertMember(long id, String email, String hash, String status) {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (?, 10, ?, ?, '홍길동', 'OWNER', ?)",
        id,
        email,
        hash,
        status);
  }

  private ResultActions login(String email, String password) throws Exception {
    Map<String, Object> body = new HashMap<>();
    body.put("email", email);
    body.put("password", password);
    return mockMvc.perform(
        post("/api/auth/login")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(body)));
  }

  private int refreshTokenCount() {
    return jdbc.queryForObject("SELECT COUNT(*) FROM refresh_token", Integer.class);
  }

  // 1
  @Test
  void 맞는_이메일과_비밀번호로_로그인하면_200과_회원_정보를_돌려준다() throws Exception {
    // Given 위 회원
    // When
    ResultActions result = login("name@company.com", PASSWORD);

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.member.id").value(1))
        .andExpect(jsonPath("$.data.member.name").value("홍길동"))
        .andExpect(jsonPath("$.data.member.email").value("name@company.com"))
        .andExpect(jsonPath("$.data.member.role").value("OWNER"))
        .andExpect(jsonPath("$.data.member.companyId").value(10))
        .andExpect(jsonPath("$.data.member.companyName").value("가나다건설"));
  }

  // 1
  @Test
  void 로그인_응답의_accessToken에는_회원_회사_역할이_담겨_있다() throws Exception {
    // Given 위 회원
    // When
    String json =
        login("name@company.com", PASSWORD).andReturn().getResponse().getContentAsString();

    // Then
    String accessToken = objectMapper.readTree(json).path("data").path("accessToken").asText();
    assertThat(accessTokenProvider.parse(accessToken)).contains(new AuthMember(1L, 10L, "OWNER"));
  }

  // 2
  @Test
  void 로그인하면_refresh_token_쿠키가_HttpOnly_Path_MaxAge_14일로_붙는다() throws Exception {
    // Given 위 회원
    // When
    ResultActions result = login("name@company.com", PASSWORD);

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(cookie().exists("refresh_token"))
        .andExpect(cookie().httpOnly("refresh_token", true))
        .andExpect(cookie().path("refresh_token", "/api/auth"))
        .andExpect(cookie().maxAge("refresh_token", 1209600));
  }

  // 2
  @Test
  void 응답_본문에는_refresh_토큰_값이_없다() throws Exception {
    // Given 위 회원
    // When
    MockHttpServletResponse response =
        login("name@company.com", PASSWORD).andReturn().getResponse();

    // Then
    Cookie cookie = response.getCookie("refresh_token");
    assertThat(cookie).isNotNull();
    String body = response.getContentAsString();
    assertThat(body).doesNotContain(cookie.getValue());
  }

  // 2
  @Test
  void 로그인하면_refresh_token에_쿠키_값의_SHA256_해시와_만료_14일_뒤가_한_행_저장된다() throws Exception {
    // Given 위 회원
    // When
    MockHttpServletResponse response =
        login("name@company.com", PASSWORD).andReturn().getResponse();

    // Then
    Cookie cookie = response.getCookie("refresh_token");
    assertThat(cookie).isNotNull();
    List<Map<String, Object>> rows =
        jdbc.queryForList("SELECT member_id, token_hash FROM refresh_token");
    assertThat(rows).hasSize(1);
    assertThat(rows.get(0).get("token_hash"))
        .isEqualTo(refreshTokenProvider.hash(cookie.getValue()));
    assertThat(jdbc.queryForObject("SELECT expires_at FROM refresh_token", LocalDateTime.class))
        .isEqualTo(LocalDateTime.of(2026, 12, 15, 10, 0, 0));
  }

  // 3
  @Test
  void 이메일_앞뒤_공백과_대문자가_있어도_같은_회원으로_로그인된다() throws Exception {
    // Given 위 회원
    // When
    ResultActions result = login(" Name@Company.com ", PASSWORD);

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.data.member.id").value(1));
  }

  // 4
  @Test
  void 같은_회원이_두_번_로그인하면_행이_2개고_첫_행은_그대로다() throws Exception {
    // Given 위 회원, 첫 로그인
    login("name@company.com", PASSWORD);
    Map<String, Object> first =
        jdbc.queryForMap("SELECT id, token_hash, expires_at FROM refresh_token");

    // When
    login("name@company.com", PASSWORD);

    // Then
    assertThat(refreshTokenCount()).isEqualTo(2);
    Map<String, Object> firstAfter =
        jdbc.queryForMap(
            "SELECT id, token_hash, expires_at FROM refresh_token WHERE id = ?", first.get("id"));
    assertThat(firstAfter).isEqualTo(first);
  }

  static Stream<Arguments> 로그인_실패_입력() {
    return Stream.of(
        Arguments.of("없는 이메일", "nobody@company.com", PASSWORD),
        Arguments.of("틀린 비밀번호", "name@company.com", "Wrong0rd!"),
        Arguments.of("INACTIVE 회원", "gone@company.com", PASSWORD));
  }

  // 5
  @ParameterizedTest(name = "{0}")
  @MethodSource("로그인_실패_입력")
  void 로그인에_실패하면_401_INVALID_CREDENTIALS_같은_메시지이고_쿠키와_행이_없다(
      String 상황, String email, String password) throws Exception {
    // Given 위 회원들 (refresh_token 행 0개)
    // When
    ResultActions result = login(email, password);

    // Then
    result
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_CREDENTIALS"))
        .andExpect(jsonPath("$.error.message").value(INVALID_CREDENTIALS_MESSAGE))
        .andExpect(header().doesNotExist("Set-Cookie"));
    assertThat(refreshTokenCount()).isZero();
  }

  static Stream<Arguments> 빈_입력() {
    return Stream.of(
        Arguments.of("이메일 null", null, PASSWORD),
        Arguments.of("이메일 빈 문자열", "", PASSWORD),
        Arguments.of("이메일 공백뿐", "   ", PASSWORD),
        Arguments.of("비밀번호 null", "name@company.com", null),
        Arguments.of("비밀번호 빈 문자열", "name@company.com", ""),
        Arguments.of("비밀번호 공백뿐", "name@company.com", "   "));
  }

  // 6
  @ParameterizedTest(name = "{0}")
  @MethodSource("빈_입력")
  void 이메일이나_비밀번호가_비었으면_400_INVALID_INPUT이고_행이_없다(String 상황, String email, String password)
      throws Exception {
    // Given 위 회원
    // When
    ResultActions result = login(email, password);

    // Then
    result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
    assertThat(refreshTokenCount()).isZero();
  }

  // 7
  @ParameterizedTest(name = "{0}")
  @ValueSource(strings = {"abc", "a@"})
  void 이메일_형식이_틀리면_400_INVALID_INPUT이다(String email) throws Exception {
    // Given 위 회원
    // When
    ResultActions result = login(email, PASSWORD);

    // Then
    result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }

  // 7
  @Test
  void 이메일이_a_at_b면_형식_오류가_아니라_401_INVALID_CREDENTIALS다() throws Exception {
    // Given 위 회원 (a@b 회원은 없음)
    // When
    ResultActions result = login("a@b", PASSWORD);

    // Then
    result
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("INVALID_CREDENTIALS"));
  }

  // 8
  @Test
  void 비밀번호_앞뒤_공백은_그대로_비교해서_다르면_401이다() throws Exception {
    // Given 위 회원 (비밀번호 Passw0rd!)
    // When
    ResultActions result = login("name@company.com", " Passw0rd! ");

    // Then
    result
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("INVALID_CREDENTIALS"));
  }

  // 9
  @Test
  void 틀린_비밀번호로_10번_시도해도_잠기지_않고_맞는_비밀번호로_로그인된다() throws Exception {
    // Given 틀린 비밀번호 10번
    for (int i = 0; i < 10; i++) {
      login("name@company.com", "Wrong0rd!");
    }

    // When
    ResultActions result = login("name@company.com", PASSWORD);

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true));
  }

  // 10
  @Test
  void 없는_이메일이어도_비밀번호_비교를_정확히_한_번_한다() throws Exception {
    // Given 위 회원들 (nobody@company.com 없음)
    // When
    login("nobody@company.com", PASSWORD);

    // Then
    assertThat(encoder.matchesCalls.get()).isEqualTo(1);
  }

  // 10
  @Test
  void 있는_회원이_틀린_비밀번호면_비밀번호_비교를_정확히_한_번_한다() throws Exception {
    // Given 위 회원
    // When
    login("name@company.com", "Wrong0rd!");

    // Then
    assertThat(encoder.matchesCalls.get()).isEqualTo(1);
  }
}
