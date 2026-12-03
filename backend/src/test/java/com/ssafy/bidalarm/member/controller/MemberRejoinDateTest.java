package com.ssafy.bidalarm.member.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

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
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** FR-USER-09.2 탈퇴 창용 날짜 조회. H2 + 바꿀 수 있는 KST 시계. */
@SpringBootTest
@AutoConfigureMockMvc
class MemberRejoinDateTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String URL = "/api/members/me/rejoin-date";
  // 2026-12-03 00:00:00 KST
  private static final Instant START_OF_DAY = Instant.parse("2026-12-02T15:00:00Z");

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
    insertMember(1, "kim@a.com", "김철수", "ACTIVE");
    insertMember(2, "park@a.com", "박탈퇴", "INACTIVE");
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

  private void insertMember(long id, String email, String name, String status) {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (?, 10, ?, ?, ?, 'OWNER', ?)",
        id,
        email,
        passwordEncoder.encode("abcd1234"),
        name,
        status);
  }

  private MvcResult queryAs(long memberId) throws Exception {
    String token = accessTokenProvider.issue(memberId, 10, "OWNER").token();
    return mockMvc.perform(get(URL).header("Authorization", "Bearer " + token)).andReturn();
  }

  // 1
  @ParameterizedTest
  @CsvSource({"2026-12-03T14:59:59Z, 2027-01-02", "2026-12-03T15:00:00Z, 2027-01-03"})
  void 조회하면_지금_KST_날짜_30일_뒤를_주고_회원은_바뀌지_않는다(String at, String expected) throws Exception {
    // Given 시계가 2026-12-03 23:59:59 또는 2026-12-04 00:00:00 KST
    clock.set(Instant.parse(at));

    // When
    MvcResult result = queryAs(1);

    // Then
    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    JsonNode data = objectMapper.readTree(result.getResponse().getContentAsString()).get("data");
    List<String> keys = new ArrayList<>();
    data.fieldNames().forEachRemaining(keys::add);
    assertThat(keys).containsExactly("rejoinableOn");
    assertThat(data.get("rejoinableOn").asText()).isEqualTo(expected);
    assertThat(jdbc.queryForObject("SELECT status FROM member WHERE id = 1", String.class))
        .isEqualTo("ACTIVE");
    assertThat(jdbc.queryForObject("SELECT withdrawn_on FROM member WHERE id = 1", LocalDate.class))
        .isNull();
  }

  // 2
  @ParameterizedTest
  @ValueSource(longs = {2, 99})
  void 유효한_Access여도_회원이_INACTIVE거나_없으면_401이다(long memberId) throws Exception {
    // Given 박탈퇴(2)는 INACTIVE, 99는 없는 회원

    // When
    MvcResult result = queryAs(memberId);

    // Then
    assertThat(result.getResponse().getStatus()).isEqualTo(401);
    assertThat(result.getResponse().getContentAsString()).contains("UNAUTHORIZED");
  }

  // 3 (회귀 보호)
  @Test
  void Access가_없으면_401이다() throws Exception {
    // When
    MvcResult result = mockMvc.perform(get(URL)).andReturn();

    // Then
    assertThat(result.getResponse().getStatus()).isEqualTo(401);
    assertThat(result.getResponse().getContentAsString()).contains("UNAUTHORIZED");
  }
}
