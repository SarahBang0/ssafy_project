package com.ssafy.bidalarm.member.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.auth.RefreshTokenProvider;
import jakarta.servlet.http.Cookie;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.PropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** OPS-01.1 Refresh 쿠키의 SameSite=Lax와 Secure. H2 + 고정 시계(KST 2026-12-01 10:00). */
class RefreshCookieAttributesTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String PASSWORD = "Passw0rd!";
  private static final String RAW = "raw-refresh-token-A";

  @TestConfiguration
  static class TestBeans {
    @Bean
    @Primary
    Clock fixedClock() {
      return Clock.fixed(Instant.parse("2026-12-01T01:00:00Z"), KST);
    }
  }

  /** Set-Cookie 한 줄을 ';'로 나눈 속성 목록 (이름 정확 비교용). */
  private static List<String> attributes(ResultActions r) {
    List<String> cookies = r.andReturn().getResponse().getHeaders("Set-Cookie");
    assertThat(cookies).hasSize(1);
    return Arrays.stream(cookies.get(0).split(";")).map(String::trim).toList();
  }

  abstract static class Base {
    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired RefreshTokenProvider refreshTokenProvider;

    @BeforeEach
    void setUp() {
      clean();
      jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
      jdbc.update(
          "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
              + " VALUES (1, 10, 'name@company.com', ?, '홍길동', 'OWNER', 'ACTIVE')",
          passwordEncoder.encode(PASSWORD));
      jdbc.update(
          "INSERT INTO refresh_token (member_id, token_hash, expires_at) VALUES (1, ?, ?)",
          refreshTokenProvider.hash(RAW),
          LocalDateTime.of(2026, 12, 15, 10, 0, 0));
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

    ResultActions login() throws Exception {
      return mockMvc
          .perform(
              post("/api/auth/login")
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(
                      objectMapper.writeValueAsString(
                          Map.of("email", "name@company.com", "password", PASSWORD))))
          .andExpect(status().isOk());
    }

    ResultActions logout() throws Exception {
      return mockMvc
          .perform(post("/api/auth/logout").cookie(new Cookie("refresh_token", RAW)))
          .andExpect(status().isOk());
    }
  }

  @Nested
  @SpringBootTest
  @AutoConfigureMockMvc
  class 설정이_없을_때 extends Base {

    // 1
    @Test
    void 로그인_쿠키에_SameSite_Lax가_있고_Secure는_없다() throws Exception {
      // Given 설정 없음 / When
      List<String> attrs = attributes(login());

      // Then
      assertThat(attrs).contains("SameSite=Lax", "HttpOnly", "Path=/api/auth", "Max-Age=1209600");
      assertThat(attrs).doesNotContain("Secure");
    }

    // 3
    @Test
    void 로그아웃_쿠키는_값이_비고_SameSite_Lax가_있으며_Secure는_없다() throws Exception {
      // Given 설정 없음 / When
      List<String> attrs = attributes(logout());

      // Then
      assertThat(attrs.get(0)).isEqualTo("refresh_token=");
      assertThat(attrs).contains("Max-Age=0", "SameSite=Lax");
      assertThat(attrs).doesNotContain("Secure");
    }
  }

  @Nested
  @SpringBootTest
  @AutoConfigureMockMvc
  @TestPropertySource(properties = "auth.cookie.secure=true")
  class Secure가_켜졌을_때 extends Base {

    // 2
    @Test
    void 로그인_쿠키에_Secure와_SameSite_Lax가_있다() throws Exception {
      // Given auth.cookie.secure=true / When
      List<String> attrs = attributes(login());

      // Then
      assertThat(attrs)
          .contains("Secure", "SameSite=Lax", "HttpOnly", "Path=/api/auth", "Max-Age=1209600");
    }

    // 4
    @Test
    void 로그아웃_쿠키는_값이_비고_Secure와_SameSite_Lax가_있다() throws Exception {
      // Given auth.cookie.secure=true / When
      List<String> attrs = attributes(logout());

      // Then
      assertThat(attrs.get(0)).isEqualTo("refresh_token=");
      assertThat(attrs).contains("Max-Age=0", "Secure", "SameSite=Lax");
    }
  }

  @Nested
  class 운영_설정_파일 {

    private Boolean read(Map<String, Object> env) throws Exception {
      PropertySource<?> main =
          new YamlPropertySourceLoader()
              .load(
                  "main-application-yml",
                  new FileSystemResource("src/main/resources/application.yml"))
              .get(0);
      StandardEnvironment environment = new StandardEnvironment();
      environment.getPropertySources().remove("systemEnvironment");
      environment.getPropertySources().remove("systemProperties");
      environment.getPropertySources().addFirst(main);
      environment.getPropertySources().addFirst(new MapPropertySource("systemEnvironment", env));
      return environment.getProperty("auth.cookie.secure", Boolean.class);
    }

    // 5
    @Test
    void AUTH_COOKIE_SECURE가_없으면_false이고_true이면_true다() throws Exception {
      // Given 운영 application.yml, PC 환경변수는 뺀다 / When / Then
      assertThat(read(Map.of())).isFalse();
      assertThat(read(Map.of("AUTH_COOKIE_SECURE", "true"))).isTrue();
    }
  }
}
