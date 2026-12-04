package com.ssafy.bidalarm.member.controller;

import static com.ssafy.bidalarm.member.controller.GoogleSignupFixtures.COMPANY_MSG;
import static com.ssafy.bidalarm.member.controller.GoogleSignupFixtures.EMAIL;
import static com.ssafy.bidalarm.member.controller.GoogleSignupFixtures.NAME_MSG;
import static com.ssafy.bidalarm.member.controller.GoogleSignupFixtures.SUB;
import static com.ssafy.bidalarm.member.controller.GoogleSignupFixtures.T1200;
import static com.ssafy.bidalarm.member.controller.GoogleSignupFixtures.counts;
import static com.ssafy.bidalarm.member.controller.GoogleSignupFixtures.signupRequest;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.IThrowableProxy;
import ch.qos.logback.core.read.ListAppender;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.auth.GoogleTicketProvider;
import com.ssafy.bidalarm.global.auth.GoogleTicketProvider.Purpose;
import com.ssafy.bidalarm.member.client.GoogleAccount;
import com.ssafy.bidalarm.member.client.GoogleClient;
import com.ssafy.bidalarm.member.controller.GoogleSignupFixtures.MutableClock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** FR-USER-10.3 구글로 처음 온 사람의 가입 API (케이스 1~7). H2 + 움직이는 KST 시계 + 가짜 GoogleClient. */
@SpringBootTest
@AutoConfigureMockMvc
class GoogleSignupTest {

  @TestConfiguration
  static class TestBeans {
    @Bean
    @Primary
    MutableClock mutableClock() {
      return new MutableClock();
    }
  }

  @MockitoBean GoogleClient googleClient;

  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired JdbcTemplate jdbc;
  @Autowired MutableClock clock;
  @Autowired GoogleTicketProvider ticketProvider;

  @BeforeEach
  void setUp() {
    GoogleSignupFixtures.clean(jdbc);
    clock.set(T1200);
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
  }

  @AfterEach
  void tearDown() {
    GoogleSignupFixtures.clean(jdbc);
  }

  // ---------- 도우미 ----------

  private String ticket() {
    return ticketProvider.issue(Purpose.SIGNUP, SUB, EMAIL);
  }

  private ResultActions signup(String ticket, String name, String companyName) throws Exception {
    return mockMvc.perform(signupRequest(objectMapper, ticket, name, companyName));
  }

  private ResultActions validSignup() throws Exception {
    return signup(ticket(), "  홍길동  ", "  새건설  ");
  }

  private JsonNode json(ResultActions result) throws Exception {
    return objectMapper.readTree(result.andReturn().getResponse().getContentAsString());
  }

  private static List<String> keys(JsonNode node) {
    List<String> keys = new ArrayList<>();
    node.fieldNames().forEachRemaining(keys::add);
    return keys;
  }

  private void insertMember(long id, String email, String status, String withdrawnOn) {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status, withdrawn_on)"
            + " VALUES (?, 10, ?, 'hash', '홍길동', 'OWNER', ?, ?)",
        id,
        email,
        status,
        withdrawnOn);
  }

  private void insertOauth(long memberId, String sub) {
    jdbc.update(
        "INSERT INTO member_oauth (member_id, provider, provider_user_id) VALUES (?, 'GOOGLE', ?)",
        memberId,
        sub);
  }

  /** 응답이 이미 기대한 코드로 끝난 뒤, 행이 안 늘었고 쿠키가 없는지. */
  private void assertNothingCreated(ResultActions result, Map<String, Integer> before)
      throws Exception {
    result.andExpect(header().doesNotExist("Set-Cookie"));
    assertThat(counts(jdbc)).isEqualTo(before);
  }

  /** 로그 전체를 모아 돌려준다. 메시지와 예외 메시지 포함. */
  private String captureLogs(ThrowingRunnable action) throws Exception {
    Logger root = (Logger) LoggerFactory.getLogger(Logger.ROOT_LOGGER_NAME);
    ListAppender<ILoggingEvent> appender = new ListAppender<>();
    appender.start();
    root.addAppender(appender);
    try {
      action.run();
      List<String> logs = new ArrayList<>();
      for (ILoggingEvent event : appender.list) {
        logs.add(event.getFormattedMessage());
        for (IThrowableProxy t = event.getThrowableProxy(); t != null; t = t.getCause()) {
          logs.add(String.valueOf(t.getMessage()));
        }
      }
      return String.join("\n", logs);
    } finally {
      root.detachAppender(appender);
    }
  }

  @FunctionalInterface
  private interface ThrowingRunnable {
    void run() throws Exception;
  }

  // ---------- 1 ----------

  // 1
  @Test
  void 확인표로_가입하면_201이고_data는_accessToken_member뿐이다() throws Exception {
    // When
    ResultActions result = validSignup();

    // Then
    result.andExpect(status().isCreated()).andExpect(jsonPath("$.success").value(true));
    JsonNode body = json(result);
    assertThat(body.get("error").isNull()).isTrue();
    assertThat(keys(body.get("data"))).containsExactlyInAnyOrder("accessToken", "member");
    assertThat(keys(body.get("data").get("member")))
        .containsExactlyInAnyOrder(
            "id", "name", "email", "role", "companyId", "companyName", "admin");
  }

  // 1
  @Test
  void 가입하면_Refresh_쿠키가_가입과_같은_모양으로_내려온다() throws Exception {
    // When
    ResultActions result = validSignup();

    // Then
    result
        .andExpect(status().isCreated())
        .andExpect(cookie().exists("refresh_token"))
        .andExpect(cookie().httpOnly("refresh_token", true))
        .andExpect(cookie().path("refresh_token", "/api/auth"))
        .andExpect(cookie().maxAge("refresh_token", 1209600));
  }

  // 1
  @Test
  void 가입하면_company_member_member_oauth_refresh_token이_한_행씩_생긴다() throws Exception {
    // When
    validSignup().andExpect(status().isCreated());

    // Then 시작할 때 있던 회사(10) 하나 + 새 회사 하나
    assertThat(counts(jdbc))
        .containsEntry("company", 2)
        .containsEntry("member", 1)
        .containsEntry("member_oauth", 1)
        .containsEntry("refresh_token", 1);
  }

  // 1
  @Test
  void 이름_회사명은_공백을_빼고_저장하고_이메일은_확인표_값이며_비밀번호는_NULL이다() throws Exception {
    // When
    validSignup().andExpect(status().isCreated());

    // Then
    Map<String, Object> member =
        jdbc.queryForMap(
            "SELECT m.name, m.email, m.password_hash, m.role, m.status, c.name AS company_name"
                + " FROM member m JOIN company c ON c.id = m.company_id");
    assertThat(member.get("name")).isEqualTo("홍길동");
    assertThat(member.get("company_name")).isEqualTo("새건설");
    assertThat(member.get("email")).isEqualTo(EMAIL);
    assertThat(member.get("password_hash")).isNull();
    assertThat(member.get("role")).isEqualTo("OWNER");
    assertThat(member.get("status")).isEqualTo("ACTIVE");
  }

  // 1
  @Test
  void member_oauth에는_GOOGLE과_확인표의_sub가_그_회원으로_저장된다() throws Exception {
    // When
    validSignup().andExpect(status().isCreated());

    // Then
    Map<String, Object> oauth =
        jdbc.queryForMap("SELECT member_id, provider, provider_user_id FROM member_oauth");
    long memberId = jdbc.queryForObject("SELECT id FROM member", Long.class);
    assertThat(((Number) oauth.get("member_id")).longValue()).isEqualTo(memberId);
    assertThat(oauth.get("provider")).isEqualTo("GOOGLE");
    assertThat(oauth.get("provider_user_id")).isEqualTo(SUB);
  }

  // 1
  @Test
  void 받은_Access로_내_정보를_조회하면_200이다() throws Exception {
    // Given
    String access = json(validSignup()).at("/data/accessToken").asText();

    // When
    ResultActions me =
        mockMvc.perform(get("/api/members/me").header("Authorization", "Bearer " + access));

    // Then
    me.andExpect(status().isOk()).andExpect(jsonPath("$.data.email").value(EMAIL));
  }

  // 1
  @Test
  void 가입에_성공해도_로그에_확인표와_이메일이_없다() throws Exception {
    // Given
    String ticket = ticket();

    // When
    String logs = captureLogs(() -> signup(ticket, "홍길동", "새건설").andExpect(status().isCreated()));

    // Then 먼저 201을 확인해 로그가 비어서 통과하는 일을 막았다
    assertThat(logs).doesNotContain(ticket).doesNotContain(EMAIL);
  }

  // ---------- 2 ----------

  // 2
  @Test
  void 요청에_다른_email이_같이_와도_확인표의_이메일로_가입한다() throws Exception {
    // Given
    var request =
        signupRequest(objectMapper, ticket(), "홍길동", "새건설", Map.of("email", "other@evil.com"));

    // When
    ResultActions result = mockMvc.perform(request);

    // Then
    result.andExpect(status().isCreated()).andExpect(jsonPath("$.data.member.email").value(EMAIL));
    assertThat(jdbc.queryForObject("SELECT email FROM member", String.class)).isEqualTo(EMAIL);
  }

  // ---------- 3 ----------

  // 3
  @Test
  void 가입한_구글_계정으로_구글_로그인을_하면_LOGGED_IN이고_같은_회원이다() throws Exception {
    // Given
    long memberId = json(validSignup()).at("/data/member/id").asLong();
    given(googleClient.verify("code-1", "nonce-1"))
        .willReturn(new GoogleAccount(SUB, EMAIL, "구글이름"));

    // When
    ResultActions result =
        mockMvc.perform(
            post("/api/auth/google")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"code-1\",\"nonce\":\"nonce-1\"}"));

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.status").value("LOGGED_IN"))
        .andExpect(jsonPath("$.data.member.id").value(memberId));
  }

  // ---------- 4 ----------

  static Stream<Arguments> 틀린_이름_회사명() {
    return Stream.of(
        Arguments.of("이름이 빈 값", "", "새건설", false, NAME_MSG),
        Arguments.of("회사명이 빈 값", "홍길동", "", false, COMPANY_MSG),
        Arguments.of("둘 다 빈 값", "", "", false, NAME_MSG),
        Arguments.of("이름과 확인표가 모두 틀림", "", "새건설", true, NAME_MSG));
  }

  // 4
  @ParameterizedTest(name = "{0}")
  @MethodSource("틀린_이름_회사명")
  void 이름_회사명이_틀리면_400_INVALID_INPUT과_01_1_문구이고_행과_쿠키가_없다(
      String label, String name, String companyName, boolean badTicket, String message)
      throws Exception {
    // Given
    Map<String, Integer> before = counts(jdbc);
    String ticket = badTicket ? "not-a-ticket" : ticket();

    // When
    ResultActions result = signup(ticket, name, companyName);

    // Then
    result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"))
        .andExpect(jsonPath("$.error.message").value(message));
    assertNothingCreated(result, before);
  }

  // 4
  @Test
  void 이름이_틀려_400을_받아도_같은_확인표로_고쳐_보내면_201이다() throws Exception {
    // Given
    String ticket = ticket();
    signup(ticket, "", "새건설").andExpect(status().isBadRequest());

    // When
    ResultActions retry = signup(ticket, "홍길동", "새건설");

    // Then
    retry.andExpect(status().isCreated());
  }

  // ---------- 5 ----------

  // 5
  @Test
  void 만든_지_9분_59초_된_확인표는_201이다() throws Exception {
    // Given
    String ticket = ticket();
    clock.set(Instant.parse("2026-12-03T03:09:59Z"));

    // When
    ResultActions result = signup(ticket, "홍길동", "새건설");

    // Then
    result.andExpect(status().isCreated());
  }

  // 5
  @ParameterizedTest
  @ValueSource(strings = {"만료_10분_00초", "null", "빈_문자열", "고친_표", "용도_link"})
  void 못_쓰는_확인표는_400_INVALID_GOOGLE_TICKET이고_행과_쿠키가_없다(String kind) throws Exception {
    // Given
    Map<String, Integer> before = counts(jdbc);
    String ticket =
        switch (kind) {
          case "null" -> null;
          case "빈_문자열" -> "";
          case "고친_표" -> {
            String[] parts = ticket().split("\\.");
            yield parts[0] + "." + parts[1] + "." + "A".repeat(parts[2].length());
          }
          case "용도_link" -> ticketProvider.issue(Purpose.LINK, SUB, EMAIL);
          default -> {
            String issued = ticket();
            clock.set(Instant.parse("2026-12-03T03:10:00Z"));
            yield issued;
          }
        };

    // When
    ResultActions result = signup(ticket, "홍길동", "새건설");

    // Then
    result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_GOOGLE_TICKET"));
    assertNothingCreated(result, before);
  }

  // 5 (회귀 보호: 공통 예외 처리)
  @Test
  void 본문이_없으면_400_INVALID_INPUT이고_행과_쿠키가_없다() throws Exception {
    // Given
    Map<String, Integer> before = counts(jdbc);

    // When
    ResultActions result = mockMvc.perform(post("/api/auth/google/signup"));

    // Then
    result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
    assertNothingCreated(result, before);
  }

  // 5 (회귀 보호: 공통 예외 처리)
  @Test
  void JSON이_깨졌으면_400_INVALID_INPUT이고_행과_쿠키가_없다() throws Exception {
    // Given
    Map<String, Integer> before = counts(jdbc);

    // When
    ResultActions result =
        mockMvc.perform(
            post("/api/auth/google/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"ticket\": "));

    // Then
    result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
    assertNothingCreated(result, before);
  }

  // ---------- 6 ----------

  // 6
  @ParameterizedTest
  @ValueSource(strings = {"ACTIVE", "INACTIVE"})
  void 같은_이메일의_회원이_있으면_409_EMAIL_ALREADY_EXISTS이고_행과_쿠키가_없다(String memberStatus) throws Exception {
    // Given
    insertMember(1, EMAIL, memberStatus, memberStatus.equals("INACTIVE") ? "2026-11-20" : null);
    Map<String, Integer> before = counts(jdbc);

    // When
    ResultActions result = signup(ticket(), "홍길동", "새건설");

    // Then
    result
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error.code").value("EMAIL_ALREADY_EXISTS"));
    assertNothingCreated(result, before);
  }

  // 6
  @ParameterizedTest
  @ValueSource(strings = {"ACTIVE", "INACTIVE"})
  void 이메일은_다르고_같은_구글_계정이_이미_이어졌으면_409_GOOGLE_ACCOUNT_CONFLICT다(String memberStatus)
      throws Exception {
    // Given
    insertMember(
        1,
        "other@company.com",
        memberStatus,
        memberStatus.equals("INACTIVE") ? "2026-11-20" : null);
    insertOauth(1, SUB);
    Map<String, Integer> before = counts(jdbc);

    // When
    ResultActions result = signup(ticket(), "홍길동", "새건설");

    // Then
    result
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error.code").value("GOOGLE_ACCOUNT_CONFLICT"));
    assertNothingCreated(result, before);
  }

  // 6
  @Test
  void 이메일과_구글_계정이_둘_다_걸리면_이메일이_먼저라_409_EMAIL_ALREADY_EXISTS다() throws Exception {
    // Given 회원 1은 같은 이메일, 회원 2는 같은 구글 계정
    insertMember(1, EMAIL, "ACTIVE", null);
    insertMember(2, "other@company.com", "ACTIVE", null);
    insertOauth(2, SUB);
    Map<String, Integer> before = counts(jdbc);

    // When
    ResultActions result = signup(ticket(), "홍길동", "새건설");

    // Then
    result
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error.code").value("EMAIL_ALREADY_EXISTS"));
    assertNothingCreated(result, before);
  }

  // 6
  @Test
  void 같은_이메일의_회원이_있어도_확인표가_틀리면_400_INVALID_GOOGLE_TICKET이다() throws Exception {
    // Given
    insertMember(1, EMAIL, "ACTIVE", null);
    Map<String, Integer> before = counts(jdbc);

    // When
    ResultActions result = signup("not-a-ticket", "홍길동", "새건설");

    // Then
    result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_GOOGLE_TICKET"));
    assertNothingCreated(result, before);
  }

  // 6
  @Test
  void 충돌_409가_나도_로그에_확인표와_이메일이_없다() throws Exception {
    // Given
    insertMember(1, EMAIL, "ACTIVE", null);
    String ticket = ticket();

    // When
    String logs = captureLogs(() -> signup(ticket, "홍길동", "새건설").andExpect(status().isConflict()));

    // Then
    assertThat(logs).doesNotContain(ticket).doesNotContain(EMAIL);
  }

  // ---------- 7 ----------

  // 7
  @Test
  void 같은_확인표로_두_번_보내면_두_번째는_409_EMAIL_ALREADY_EXISTS이고_회원은_하나다() throws Exception {
    // Given
    String ticket = ticket();
    signup(ticket, "홍길동", "새건설").andExpect(status().isCreated());

    // When
    ResultActions second = signup(ticket, "홍길동", "새건설");

    // Then
    second
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error.code").value("EMAIL_ALREADY_EXISTS"));
    assertThat(counts(jdbc)).containsEntry("member", 1).containsEntry("member_oauth", 1);
  }
}
