package com.ssafy.bidalarm.member.service;

import static com.ssafy.bidalarm.member.service.MemberPurgeFixtures.JAN_2_START;
import static com.ssafy.bidalarm.member.service.MemberPurgeFixtures.clean;
import static com.ssafy.bidalarm.member.service.MemberPurgeFixtures.insertCompany;
import static com.ssafy.bidalarm.member.service.MemberPurgeFixtures.insertWatch;
import static com.ssafy.bidalarm.member.service.MemberPurgeFixtures.row;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import com.ssafy.bidalarm.member.service.MemberPurgeFixtures.MutableClock;
import java.time.Instant;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** FR-USER-09.3 지운 뒤 같은 이메일로 새 가입, 다시 탈퇴해도 지우기 성공 (케이스 6·7). 실제 API 사용. */
@SpringBootTest
@AutoConfigureMockMvc
class MemberPurgeRejoinTest {

  // 2026-12-03 12:00 KST
  private static final Instant WITHDRAW_DAY = Instant.parse("2026-12-03T03:00:00Z");
  // 2027-02-01 00:00 KST = 2027-01-02 + 30일
  private static final Instant SECOND_PURGE_DAY = Instant.parse("2027-01-31T15:00:00Z");
  private static final String OLD_PASSWORD = "abcd1234";
  private static final String NEW_PASSWORD = "newpass99";
  private static final String EMAIL = "kim@a.com";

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
  @Autowired MemberPurgeService service;

  @BeforeEach
  void setUp() {
    clean(jdbc);
    clock.set(WITHDRAW_DAY);
    insertCompany(jdbc, 10);
    jdbc.update(
        "UPDATE company SET region = '서울', budget_min = 1000000, budget_max = 50000000 WHERE id = 10");
    jdbc.update(
        "INSERT INTO company_keyword (company_id, type, keyword) VALUES (10, 'INCLUDE', '청소')");
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (1, 10, ?, ?, '김철수', 'OWNER', 'ACTIVE')",
        EMAIL,
        passwordEncoder.encode(OLD_PASSWORD));
    insertWatch(jdbc, 10, 1, "R26BK00000001");
  }

  @AfterEach
  void tearDown() {
    clean(jdbc);
  }

  private MvcResult withdraw(long memberId, long companyId, String password) throws Exception {
    String token = accessTokenProvider.issue(memberId, companyId, "OWNER").token();
    return mockMvc
        .perform(
            delete("/api/members/me")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"password\":\"" + password + "\"}"))
        .andReturn();
  }

  /** 김철수가 2026-12-03에 탈퇴하고 2027-01-02에 지워진 상태로 만든다. */
  private void withdrawnAndPurged() throws Exception {
    assertThat(withdraw(1, 10, OLD_PASSWORD).getResponse().getStatus()).isEqualTo(200);
    clock.set(JAN_2_START);
    assertThat(service.purge()).isEqualTo(1);
  }

  private MvcResult signup() throws Exception {
    return mockMvc
        .perform(
            post("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"email\":\""
                        + EMAIL
                        + "\",\"password\":\""
                        + NEW_PASSWORD
                        + "\",\"name\":\"새사람\",\"companyName\":\"새회사\"}"))
        .andReturn();
  }

  private int login(String password) throws Exception {
    return mockMvc
        .perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + EMAIL + "\",\"password\":\"" + password + "\"}"))
        .andReturn()
        .getResponse()
        .getStatus();
  }

  private JsonNode data(MvcResult result) throws Exception {
    return objectMapper.readTree(result.getResponse().getContentAsString()).get("data");
  }

  // 6
  @Test
  void 지운_뒤에는_같은_이메일의_중복_확인이_available_true다() throws Exception {
    // Given
    withdrawnAndPurged();

    // When
    MvcResult result =
        mockMvc.perform(get("/api/auth/email-check").param("email", EMAIL)).andReturn();

    // Then
    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    assertThat(data(result).get("available").asBoolean()).isTrue();
  }

  // 6
  @Test
  void 지운_뒤_같은_이메일로_가입하면_201이고_새_회원_새_회사_id가_예전과_다르다() throws Exception {
    // Given
    withdrawnAndPurged();

    // When
    MvcResult result = signup();

    // Then
    assertThat(result.getResponse().getStatus()).isEqualTo(201);
    JsonNode member = data(result).get("member");
    assertThat(member.get("id").asLong()).isNotEqualTo(1L);
    assertThat(member.get("companyId").asLong()).isNotEqualTo(10L);
    assertThat(row(jdbc, 1).get("email")).isEqualTo("withdrawn-1");
  }

  // 6
  @Test
  void 새로_가입하면_옛_비밀번호는_401이고_새_비밀번호는_200이다() throws Exception {
    // Given
    withdrawnAndPurged();
    assertThat(signup().getResponse().getStatus()).isEqualTo(201);

    // When
    int oldLogin = login(OLD_PASSWORD);
    int newLogin = login(NEW_PASSWORD);

    // Then
    assertThat(oldLogin).isEqualTo(401);
    assertThat(newLogin).isEqualTo(200);
  }

  // 6
  @Test
  void 새_회사에는_예전_지역_예산_키워드_찜이_없다() throws Exception {
    // Given
    withdrawnAndPurged();
    MvcResult signup = signup();
    assertThat(signup.getResponse().getStatus()).isEqualTo(201);
    long newCompanyId = data(signup).get("member").get("companyId").asLong();

    // When
    Integer keywords =
        jdbc.queryForObject(
            "SELECT COUNT(*) FROM company_keyword WHERE company_id = ?",
            Integer.class,
            newCompanyId);
    Integer watches =
        jdbc.queryForObject(
            "SELECT COUNT(*) FROM watch WHERE company_id = ?", Integer.class, newCompanyId);
    Map<String, Object> company =
        jdbc.queryForMap(
            "SELECT region, budget_min, budget_max FROM company WHERE id = ?", newCompanyId);

    // Then
    assertThat(company.get("region")).isNull();
    assertThat(company.get("budget_min")).isNull();
    assertThat(company.get("budget_max")).isNull();
    assertThat(keywords).isZero();
    assertThat(watches).isZero();
  }

  // 7
  @Test
  void 새로_가입한_사람이_다시_탈퇴하고_30일이_지나면_지워지고_예전_행은_그대로다() throws Exception {
    // Given 예전 회원은 지워졌고, 같은 이메일로 새로 가입해 2027-01-02에 다시 탈퇴함
    withdrawnAndPurged();
    MvcResult signup = signup();
    assertThat(signup.getResponse().getStatus()).isEqualTo(201);
    long newId = data(signup).get("member").get("id").asLong();
    long newCompanyId = data(signup).get("member").get("companyId").asLong();
    assertThat(withdraw(newId, newCompanyId, NEW_PASSWORD).getResponse().getStatus())
        .isEqualTo(200);
    Map<String, Object> oldRow = row(jdbc, 1);
    clock.set(SECOND_PURGE_DAY);

    // When
    int purged = service.purge();

    // Then
    assertThat(purged).isEqualTo(1);
    assertThat(row(jdbc, newId).get("email")).isEqualTo("withdrawn-" + newId);
    assertThat(row(jdbc, 1)).isEqualTo(oldRow);
  }
}
