package com.ssafy.bidalarm.member.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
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
import org.springframework.test.web.servlet.MvcResult;

/** FR-USER-09.1 탈퇴한 날짜 저장과 응답의 다시 가입할 수 있는 날. H2 + 바꿀 수 있는 KST 시계. */
@SpringBootTest
@AutoConfigureMockMvc
class MemberWithdrawDateTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String PASSWORD = "abcd1234";
  // 2026-12-03 00:00:00 KST
  private static final Instant START_OF_DAY = Instant.parse("2026-12-02T15:00:00Z");
  // 2026-12-03 23:59:59 KST
  private static final Instant END_OF_DAY = Instant.parse("2026-12-03T14:59:59Z");

  /** 테스트가 시각을 옮길 수 있는 시계. */
  static final class MutableClock extends Clock {
    private volatile Instant instant = START_OF_DAY;

    void set(Instant next) {
      this.instant = next;
    }

    @Override
    public ZoneId getZone() {
      return KST;
    }

    @Override
    public Clock withZone(ZoneId zone) {
      return this;
    }

    @Override
    public Instant instant() {
      return instant;
    }
  }

  @TestConfiguration
  static class TestBeans {
    @Bean
    @Primary
    MutableClock mutableClock() {
      return new MutableClock();
    }
  }

  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired JdbcTemplate jdbc;
  @Autowired MutableClock clock;
  @Autowired AccessTokenProvider accessTokenProvider;
  @Autowired PasswordEncoder passwordEncoder;

  @BeforeEach
  void setUp() {
    clean();
    clock.set(START_OF_DAY);
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    insertMember(1, "kim@a.com", "김철수");
    insertMember(2, "lee@a.com", "이영희");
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

  private void insertMember(long id, String email, String name) {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (?, 10, ?, ?, ?, 'OWNER', 'ACTIVE')",
        id,
        email,
        passwordEncoder.encode(PASSWORD),
        name);
  }

  /** 지금 시계 기준으로 새로 발급한 Access로 탈퇴한다. */
  private MvcResult withdraw(long memberId, String password) throws Exception {
    String token = accessTokenProvider.issue(memberId, 10, "OWNER").token();
    return mockMvc
        .perform(
            delete("/api/members/me")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"password\":\"" + password + "\"}"))
        .andReturn();
  }

  private LocalDate withdrawnOn(long memberId) {
    return jdbc.queryForObject(
        "SELECT withdrawn_on FROM member WHERE id = ?", LocalDate.class, memberId);
  }

  private String statusOf(long memberId) {
    return jdbc.queryForObject("SELECT status FROM member WHERE id = ?", String.class, memberId);
  }

  private String body(MvcResult r) throws Exception {
    return r.getResponse().getContentAsString();
  }

  // 1
  @ParameterizedTest
  @ValueSource(strings = {"2026-12-02T15:00:00Z", "2026-12-03T14:59:59Z"})
  void 같은_날_아무_시각에_탈퇴해도_withdrawn_on은_그날이고_다시_가입일은_30일_뒤다(String at) throws Exception {
    // Given 시계 2026-12-03 00:00:00 또는 23:59:59 KST
    clock.set(Instant.parse(at));

    // When
    MvcResult result = withdraw(1, PASSWORD);

    // Then
    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    JsonNode data = objectMapper.readTree(body(result)).get("data");
    List<String> keys = new ArrayList<>();
    data.fieldNames().forEachRemaining(keys::add);
    assertThat(keys).containsExactly("rejoinableOn");
    assertThat(data.get("rejoinableOn").asText()).isEqualTo("2027-01-02");
    assertThat(withdrawnOn(1)).isEqualTo(LocalDate.of(2026, 12, 3));
  }

  // 2
  @Test
  void 윤년_2028_01_30에_탈퇴하면_다시_가입일은_2028_02_29다() throws Exception {
    // Given 시계 2028-01-30 12:00 KST
    clock.set(Instant.parse("2028-01-30T03:00:00Z"));

    // When
    MvcResult result = withdraw(1, PASSWORD);

    // Then
    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    assertThat(objectMapper.readTree(body(result)).get("data").get("rejoinableOn").asText())
        .isEqualTo("2028-02-29");
    assertThat(withdrawnOn(1)).isEqualTo(LocalDate.of(2028, 1, 30));
  }

  // 3 (회귀 보호)
  @Test
  void 다른_회원이_탈퇴해도_ACTIVE_회원과_새_가입_회원의_withdrawn_on은_NULL이다() throws Exception {
    // Given 김철수가 탈퇴함, 새 회원이 가입함
    assertThat(withdraw(1, PASSWORD).getResponse().getStatus()).isEqualTo(200);
    mockMvc
        .perform(
            post("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"email\":\"new@a.com\",\"password\":\"abcd1234\","
                        + "\"name\":\"새사람\",\"companyName\":\"새회사\"}"))
        .andReturn();

    // When
    LocalDate lee = withdrawnOn(2);
    LocalDate fresh =
        jdbc.queryForObject(
            "SELECT withdrawn_on FROM member WHERE email = 'new@a.com'", LocalDate.class);
    Integer freshRows =
        jdbc.queryForObject("SELECT COUNT(*) FROM member WHERE email = 'new@a.com'", Integer.class);

    // Then
    assertThat(freshRows).isEqualTo(1);
    assertThat(lee).isNull();
    assertThat(fresh).isNull();
  }

  // 4 (회귀 보호)
  @Test
  void 비밀번호가_틀리면_400이고_withdrawn_on은_NULL이며_응답에_날짜가_없다() throws Exception {
    // When
    MvcResult result = withdraw(1, "abcd1235");

    // Then
    assertThat(result.getResponse().getStatus()).isEqualTo(400);
    assertThat(body(result)).contains("INVALID_CURRENT_PASSWORD").doesNotContain("rejoinableOn");
    assertThat(withdrawnOn(1)).isNull();
    assertThat(statusOf(1)).isEqualTo("ACTIVE");
  }

  // 5
  @Test
  void 이미_탈퇴한_회원이_다음_날_다시_탈퇴하면_401이고_withdrawn_on은_그대로다() throws Exception {
    // Given 김철수가 2026-12-03에 탈퇴함
    clock.set(START_OF_DAY);
    assertThat(withdraw(1, PASSWORD).getResponse().getStatus()).isEqualTo(200);

    // When 2026-12-04에 같은 회원으로 다시 탈퇴 (그 시계 기준 새 Access)
    clock.set(Instant.parse("2026-12-03T15:00:00Z"));
    MvcResult second = withdraw(1, PASSWORD);

    // Then
    assertThat(second.getResponse().getStatus()).isEqualTo(401);
    assertThat(body(second)).contains("UNAUTHORIZED");
    assertThat(withdrawnOn(1)).isEqualTo(LocalDate.of(2026, 12, 3));
  }
}
