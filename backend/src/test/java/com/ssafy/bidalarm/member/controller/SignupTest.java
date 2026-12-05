package com.ssafy.bidalarm.member.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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

/** FR-USER-01.3 가입 API. H2 + 고정 시계(KST 2026-12-01 10:00). */
@SpringBootTest
@AutoConfigureMockMvc
class SignupTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String PASSWORD_MESSAGE = "비밀번호는 8~64자, 영문과 숫자를 포함해야 해요";
  private static final String COMPANY_MESSAGE = "회사명은 1~100자로 입력해 주세요";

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
  @Autowired PasswordEncoder passwordEncoder;

  @Value("${auth.jwt.secret}")
  String secret;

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

  private void insertMember(long id, String email, String status) {
    jdbc.update("INSERT INTO company (id, name) VALUES (?, '기존건설')", id);
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (?, ?, ?, 'unused-hash', '홍길동', 'OWNER', ?)",
        id,
        id,
        email,
        status);
  }

  private String body(String email, String password, String name, String companyName)
      throws Exception {
    Map<String, String> map = new LinkedHashMap<>();
    map.put("email", email);
    map.put("password", password);
    map.put("name", name);
    map.put("companyName", companyName);
    return objectMapper.writeValueAsString(map);
  }

  private ResultActions signup(String json) throws Exception {
    return mockMvc.perform(
        post("/api/auth/signup").contentType(MediaType.APPLICATION_JSON).content(json));
  }

  private ResultActions 유효한_가입() throws Exception {
    return signup(body(" New@B.com ", "abcd1234", " 홍길동 ", " 가나다건설 "));
  }

  private int count(String table) {
    return jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
  }

  // 1
  @Test
  void 유효한_입력이면_Access_없이도_201이고_정규화된_회원_정보를_돌려준다() throws Exception {
    // When
    ResultActions result = 유효한_가입();

    // Then
    result
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.member.id").isNumber())
        .andExpect(jsonPath("$.data.member.name").value("홍길동"))
        .andExpect(jsonPath("$.data.member.email").value("new@b.com"))
        .andExpect(jsonPath("$.data.member.role").value("OWNER"))
        .andExpect(jsonPath("$.data.member.companyId").isNumber())
        .andExpect(jsonPath("$.data.member.companyName").value("가나다건설"));

    String json = result.andReturn().getResponse().getContentAsString();
    long memberId = objectMapper.readTree(json).at("/data/member/id").asLong();
    long companyId = objectMapper.readTree(json).at("/data/member/companyId").asLong();
    assertThat(jdbc.queryForObject("SELECT id FROM member", Long.class)).isEqualTo(memberId);
    assertThat(jdbc.queryForObject("SELECT id FROM company", Long.class)).isEqualTo(companyId);
  }

  // 2
  @Test
  void 가입하면_회사_1행과_OWNER_ACTIVE_회원_1행이_저장된다() throws Exception {
    // When
    유효한_가입();

    // Then
    assertThat(count("company")).isEqualTo(1);
    Map<String, Object> company = jdbc.queryForMap("SELECT * FROM company");
    assertThat(company.get("NAME")).isEqualTo("가나다건설");
    assertThat(company.get("BUSINESS_NO")).isNull();
    assertThat(company.get("REGION")).isNull();
    assertThat(company.get("INDUSTRY")).isNull();
    assertThat(company.get("BUDGET_MIN")).isNull();
    assertThat(company.get("BUDGET_MAX")).isNull();
    assertThat(company.get("NEGOTIATION_ONLY")).isEqualTo(false);

    assertThat(count("member")).isEqualTo(1);
    Map<String, Object> member = jdbc.queryForMap("SELECT * FROM member");
    assertThat(member.get("EMAIL")).isEqualTo("new@b.com");
    assertThat(member.get("NAME")).isEqualTo("홍길동");
    assertThat(member.get("ROLE")).isEqualTo("OWNER");
    assertThat(member.get("STATUS")).isEqualTo("ACTIVE");
    assertThat(member.get("COMPANY_ID")).isEqualTo(company.get("ID"));
  }

  // 3
  @Test
  void 비밀번호는_원문이_아닌_BCrypt_해시로_저장된다() throws Exception {
    // When
    유효한_가입();

    // Then
    String hash = jdbc.queryForObject("SELECT password_hash FROM member", String.class);
    assertThat(hash).startsWith("$2");
    assertThat(hash).isNotEqualTo("abcd1234");
    assertThat(passwordEncoder.matches("abcd1234", hash)).isTrue();
  }

  // 4
  @Test
  void 같은_비밀번호로_가입한_두_사람의_해시는_서로_다르다() throws Exception {
    // When
    signup(body("one@b.com", "abcd1234", "일번", "일번건설"));
    signup(body("two@b.com", "abcd1234", "이번", "이번건설"));

    // Then
    assertThat(count("member")).isEqualTo(2);
    String h1 =
        jdbc.queryForObject(
            "SELECT password_hash FROM member WHERE email = 'one@b.com'", String.class);
    String h2 =
        jdbc.queryForObject(
            "SELECT password_hash FROM member WHERE email = 'two@b.com'", String.class);
    assertThat(h1).isNotEqualTo(h2);
  }

  // 5
  @Test
  void 이미_있는_이메일이면_정규화해도_409_EMAIL_ALREADY_EXISTS이고_행이_늘지_않는다() throws Exception {
    // Given
    insertMember(1, "a@b.com", "ACTIVE");

    // When
    ResultActions result = signup(body(" A@B.COM ", "abcd1234", "홍길동", "새건설"));

    // Then
    result
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("EMAIL_ALREADY_EXISTS"))
        .andExpect(jsonPath("$.error.message").value("이미 가입된 이메일이에요"));
    assertThat(count("company")).isEqualTo(1);
    assertThat(count("member")).isEqualTo(1);
  }

  // 6
  @Test
  void INACTIVE_회원의_이메일로도_409이고_행이_늘지_않는다() throws Exception {
    // Given
    insertMember(1, "gone@b.com", "INACTIVE");

    // When
    ResultActions result = signup(body("gone@b.com", "abcd1234", "홍길동", "새건설"));

    // Then
    result
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error.code").value("EMAIL_ALREADY_EXISTS"));
    assertThat(count("company")).isEqualTo(1);
    assertThat(count("member")).isEqualTo(1);
  }

  // 8
  @Test
  void 비밀번호_규칙을_어기면_400_INVALID_INPUT이고_저장되지_않는다() throws Exception {
    // When
    ResultActions result = signup(body("new@b.com", "abcdefgh", "홍길동", "가나다건설"));

    // Then
    result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"))
        .andExpect(jsonPath("$.error.message").value(PASSWORD_MESSAGE));
    assertThat(count("company")).isZero();
    assertThat(count("member")).isZero();
  }

  // 8
  @Test
  void 회사명이_빈_값이면_400_INVALID_INPUT이고_저장되지_않는다() throws Exception {
    // When
    ResultActions result = signup(body("new@b.com", "abcd1234", "홍길동", "   "));

    // Then
    result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"))
        .andExpect(jsonPath("$.error.message").value(COMPANY_MESSAGE));
    assertThat(count("company")).isZero();
    assertThat(count("member")).isZero();
  }

  // 9
  @Test
  void 응답_본문에_비밀번호와_해시가_없다() throws Exception {
    // When
    ResultActions result = 유효한_가입();

    // Then
    result
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.data.member.password").doesNotExist())
        .andExpect(jsonPath("$.data.member.passwordHash").doesNotExist())
        .andExpect(jsonPath("$.data.password").doesNotExist())
        .andExpect(jsonPath("$.data.passwordHash").doesNotExist());
    String text = result.andReturn().getResponse().getContentAsString();
    assertThat(text).doesNotContain("abcd1234").doesNotContain("$2");
  }

  // 10
  @Test
  void 만료된_Access가_Authorization에_있어도_201이다() throws Exception {
    // Given 09:30 발급 → 10:00 정각 만료된 Access
    Clock at0930 = Clock.fixed(Instant.parse("2026-12-01T00:30:00Z"), KST);
    String expired = new AccessTokenProvider(secret, at0930).issue(1L, 10L, "OWNER").token();

    // When
    ResultActions result =
        mockMvc.perform(
            post("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body("new@b.com", "abcd1234", "홍길동", "가나다건설"))
                .header("Authorization", "Bearer " + expired));

    // Then
    result.andExpect(status().isCreated());
  }
}
