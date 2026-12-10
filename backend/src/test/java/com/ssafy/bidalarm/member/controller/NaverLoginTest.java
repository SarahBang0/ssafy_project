package com.ssafy.bidalarm.member.controller;

import static com.ssafy.bidalarm.member.controller.GoogleSignupFixtures.counts;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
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
import com.ssafy.bidalarm.global.auth.NaverTicket;
import com.ssafy.bidalarm.global.auth.NaverTicketProvider;
import com.ssafy.bidalarm.global.auth.NaverTicketProvider.Purpose;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.client.NaverAccount;
import com.ssafy.bidalarm.member.client.NaverClient;
import com.ssafy.bidalarm.member.controller.GoogleSignupFixtures.MutableClock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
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

/** FR-USER-10.12 네이버 로그인 API. H2 + 고정 KST 시계(2026-12-03 12:00) + 가짜 NaverClient. */
@SpringBootTest
@AutoConfigureMockMvc
class NaverLoginTest {

  private static final String CODE = "auth-code-secret-777";
  private static final String STATE = "state-abc";
  private static final String NAVER_ID = "naver-id-1";

  @TestConfiguration
  static class TestBeans {
    @Bean
    @Primary
    MutableClock mutableClock() {
      return new MutableClock();
    }
  }

  @MockitoBean NaverClient naverClient;

  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired JdbcTemplate jdbc;
  @Autowired NaverTicketProvider naverTicketProvider;

  @BeforeEach
  void setUp() {
    GoogleSignupFixtures.clean(jdbc);
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
  }

  @AfterEach
  void tearDown() {
    GoogleSignupFixtures.clean(jdbc);
  }

  // ---------- 준비 도우미 ----------

  private void insertMember(
      long id, String email, String passwordHash, String status, String withdrawnOn) {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status, withdrawn_on)"
            + " VALUES (?, 10, ?, ?, '홍길동', 'OWNER', ?, ?)",
        id,
        email,
        passwordHash,
        status,
        withdrawnOn);
  }

  private void insertOauth(long memberId, String provider, String userId) {
    jdbc.update(
        "INSERT INTO member_oauth (member_id, provider, provider_user_id) VALUES (?, ?, ?)",
        memberId,
        provider,
        userId);
  }

  private void naverReturns(String id, String email, String name) {
    given(naverClient.verify(CODE, STATE)).willReturn(new NaverAccount(id, email, name));
  }

  private ResultActions naver() throws Exception {
    Map<String, Object> body = new HashMap<>();
    body.put("code", CODE);
    body.put("state", STATE);
    return mockMvc.perform(
        post("/api/auth/naver")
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

  // ---------- 1 ----------

  private void givenLinkedActiveMember() {
    insertMember(1, "name@company.com", "hash", "ACTIVE", null);
    insertOauth(1, "NAVER", NAVER_ID);
    naverReturns(NAVER_ID, "other@naver.com", "네이버이름");
  }

  // 1
  @Test
  void 이어진_ACTIVE_회원이면_LOGGED_IN이고_data는_status_accessToken_member_세_키뿐이다() throws Exception {
    // Given
    givenLinkedActiveMember();

    // When
    ResultActions result = naver();

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true));
    JsonNode data = json(result).get("data");
    assertThat(keys(data)).containsExactlyInAnyOrder("status", "accessToken", "member");
    assertThat(data.get("status").asText()).isEqualTo("LOGGED_IN");
    assertThat(data.get("member").get("id").asLong()).isEqualTo(1);
    assertThat(data.get("member").get("email").asText()).isEqualTo("name@company.com");
  }

  // 1
  @Test
  void LOGGED_IN이면_refresh_token_쿠키가_로그인과_같은_속성으로_붙는다() throws Exception {
    // Given
    givenLinkedActiveMember();

    // When
    ResultActions result = naver();

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(cookie().exists("refresh_token"))
        .andExpect(cookie().httpOnly("refresh_token", true))
        .andExpect(cookie().path("refresh_token", "/api/auth"))
        .andExpect(cookie().maxAge("refresh_token", 1209600));
  }

  // 1
  @Test
  void LOGGED_IN이면_refresh_token_행이_그_회원으로_하나_생긴다() throws Exception {
    // Given
    givenLinkedActiveMember();

    // When
    naver();

    // Then
    List<Map<String, Object>> rows = jdbc.queryForList("SELECT member_id FROM refresh_token");
    assertThat(rows).hasSize(1);
    assertThat(((Number) rows.get(0).get("member_id")).longValue()).isEqualTo(1);
  }

  // ---------- 2 ----------

  /** 인자: 상황, 이어진 네이버 id 여부. */
  static Stream<Arguments> 탈퇴_회원() {
    return Stream.of(
        Arguments.of("id로 이어진 INACTIVE", true), Arguments.of("이메일만 같은 INACTIVE", false));
  }

  private void givenInactiveMember(boolean linked) {
    if (linked) {
      insertMember(4, "gone@company.com", "hash", "INACTIVE", "2026-12-03");
      insertOauth(4, "NAVER", NAVER_ID);
      naverReturns(NAVER_ID, "other@naver.com", "네이버이름");
    } else {
      insertMember(4, "gone@naver.com", "hash", "INACTIVE", "2026-12-03");
      naverReturns("naver-new", "gone@naver.com", "네이버이름");
    }
  }

  // 2
  @ParameterizedTest(name = "{0}")
  @MethodSource("탈퇴_회원")
  void 탈퇴한_회원이면_WITHDRAWN과_탈퇴일_더하기_30일을_돌려준다(String 상황, boolean linked) throws Exception {
    // Given
    givenInactiveMember(linked);

    // When
    ResultActions result = naver();

    // Then
    result.andExpect(status().isOk());
    JsonNode data = json(result).get("data");
    assertThat(keys(data)).containsExactlyInAnyOrder("status", "rejoinableOn");
    assertThat(data.get("status").asText()).isEqualTo("WITHDRAWN");
    assertThat(data.get("rejoinableOn").asText()).isEqualTo("2027-01-02");
  }

  // 2
  @ParameterizedTest(name = "{0}")
  @MethodSource("탈퇴_회원")
  void WITHDRAWN이면_쿠키가_없고_네_테이블의_행_수가_그대로다(String 상황, boolean linked) throws Exception {
    // Given
    givenInactiveMember(linked);
    Map<String, Integer> before = counts(jdbc);

    // When
    ResultActions result = naver();

    // Then
    result.andExpect(status().isOk()).andExpect(header().doesNotExist("Set-Cookie"));
    assertThat(counts(jdbc)).isEqualTo(before);
  }

  // ---------- 3 ----------

  private void givenNewNaverAccount() {
    insertMember(1, "name@company.com", "hash", "ACTIVE", null);
    insertOauth(1, "NAVER", "naver-other");
    naverReturns("naver-new", "new@naver.com", "홍길동");
  }

  // 3
  @Test
  void 처음_온_사람이면_SIGNUP_REQUIRED와_ticket_email_name만_내려간다() throws Exception {
    // Given
    givenNewNaverAccount();

    // When
    ResultActions result = naver();

    // Then
    result.andExpect(status().isOk());
    JsonNode data = json(result).get("data");
    assertThat(keys(data)).containsExactlyInAnyOrder("status", "ticket", "email", "name");
    assertThat(data.get("status").asText()).isEqualTo("SIGNUP_REQUIRED");
    assertThat(data.get("email").asText()).isEqualTo("new@naver.com");
    assertThat(data.get("name").asText()).isEqualTo("홍길동");
  }

  // 3
  @Test
  void SIGNUP_REQUIRED의_ticket은_signup_용도로_네이버_id와_이메일이_담겨_있다() throws Exception {
    // Given
    givenNewNaverAccount();

    // When
    String ticket = json(naver()).get("data").get("ticket").asText();

    // Then
    assertThat(naverTicketProvider.parse(ticket, Purpose.SIGNUP))
        .contains(new NaverTicket("naver-new", "new@naver.com"));
    assertThat(naverTicketProvider.parse(ticket, Purpose.LINK)).isEmpty();
  }

  // 3
  @Test
  void SIGNUP_REQUIRED이면_쿠키가_없고_네_테이블의_행_수가_그대로다() throws Exception {
    // Given
    givenNewNaverAccount();
    Map<String, Integer> before = counts(jdbc);

    // When
    ResultActions result = naver();

    // Then
    result.andExpect(status().isOk()).andExpect(header().doesNotExist("Set-Cookie"));
    assertThat(counts(jdbc)).isEqualTo(before);
  }

  // ---------- 4 ----------

  private void givenSameEmailPasswordlessWithGoogle() {
    insertMember(1, "same@naver.com", null, "ACTIVE", null);
    insertOauth(1, "GOOGLE", "google-sub-1");
    naverReturns("naver-new", "same@naver.com", "네이버이름");
  }

  // 4
  @Test
  void 비밀번호_없고_GOOGLE만_이어진_회원이면_OTHER_PROVIDER와_provider만_내려온다() throws Exception {
    // Given
    givenSameEmailPasswordlessWithGoogle();

    // When
    ResultActions result = naver();

    // Then
    result.andExpect(status().isOk());
    JsonNode data = json(result).get("data");
    assertThat(keys(data)).containsExactlyInAnyOrder("status", "provider");
    assertThat(data.get("status").asText()).isEqualTo("OTHER_PROVIDER");
    assertThat(data.get("provider").asText()).isEqualTo("GOOGLE");
  }

  // 4
  @Test
  void OTHER_PROVIDER면_쿠키가_없고_행_수가_그대로다() throws Exception {
    // Given
    givenSameEmailPasswordlessWithGoogle();
    Map<String, Integer> before = counts(jdbc);

    // When
    ResultActions result = naver();

    // Then
    result.andExpect(status().isOk()).andExpect(header().doesNotExist("Set-Cookie"));
    assertThat(counts(jdbc)).isEqualTo(before);
  }

  // ---------- 5 ----------

  // 5
  @ParameterizedTest(name = "비밀번호 {0}")
  @MethodSource("비밀번호_유무")
  void 같은_이메일_회원이_다른_네이버_계정과_이어져_있으면_409_NAVER_ACCOUNT_CONFLICT다(String 상황, String passwordHash)
      throws Exception {
    // Given
    insertMember(1, "same@naver.com", passwordHash, "ACTIVE", null);
    insertOauth(1, "NAVER", "naver-old");
    naverReturns("naver-new", "same@naver.com", "네이버이름");
    Map<String, Integer> before = counts(jdbc);

    // When
    ResultActions result = naver();

    // Then
    result
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("NAVER_ACCOUNT_CONFLICT"));
    assertThat(counts(jdbc)).isEqualTo(before);
  }

  static Stream<Arguments> 비밀번호_유무() {
    return Stream.of(Arguments.of("있음", "hash"), Arguments.of("없음", null));
  }

  // ---------- 6 ----------

  /** 인자: 상황, 비밀번호, 이어진 provider(null이면 없음). */
  static Stream<Arguments> 연결_확인표_대상() {
    return Stream.of(
        Arguments.of("비밀번호 있음, 구글 없음", "hash", null),
        Arguments.of("비밀번호 있음, 구글 이어짐", "hash", "GOOGLE"),
        Arguments.of("비밀번호도 provider도 없음", null, null));
  }

  private void givenSameEmailForLink(String passwordHash, String provider) {
    insertMember(1, "same@naver.com", passwordHash, "ACTIVE", null);
    if (provider != null) {
      insertOauth(1, provider, "google-sub-1");
    }
    naverReturns("naver-new", "same@naver.com", "네이버이름");
  }

  // 6
  @ParameterizedTest(name = "{0}")
  @MethodSource("연결_확인표_대상")
  void 같은_이메일_회원이_있으면_PASSWORD_REQUIRED와_ticket_email만_내려간다(
      String 상황, String passwordHash, String provider) throws Exception {
    // Given
    givenSameEmailForLink(passwordHash, provider);

    // When
    ResultActions result = naver();

    // Then
    result.andExpect(status().isOk());
    JsonNode data = json(result).get("data");
    assertThat(keys(data)).containsExactlyInAnyOrder("status", "ticket", "email");
    assertThat(data.get("status").asText()).isEqualTo("PASSWORD_REQUIRED");
    assertThat(data.get("email").asText()).isEqualTo("same@naver.com");
  }

  // 6
  @ParameterizedTest(name = "{0}")
  @MethodSource("연결_확인표_대상")
  void PASSWORD_REQUIRED의_ticket은_link_용도로_네이버_id와_이메일이_담겨_있다(
      String 상황, String passwordHash, String provider) throws Exception {
    // Given
    givenSameEmailForLink(passwordHash, provider);

    // When
    String ticket = json(naver()).get("data").get("ticket").asText();

    // Then
    assertThat(naverTicketProvider.parse(ticket, Purpose.LINK))
        .contains(new NaverTicket("naver-new", "same@naver.com"));
    assertThat(naverTicketProvider.parse(ticket, Purpose.SIGNUP)).isEmpty();
  }

  // ---------- 7 ----------

  // 7
  @Test
  void 네이버_id로_이어진_회원이_있으면_이메일이_같은_다른_ACTIVE_회원이_있어도_이어진_회원으로_LOGGED_IN이다() throws Exception {
    // Given 이어진 회원 1, 네이버 이메일은 다른 ACTIVE 회원 3과 같음
    insertMember(1, "name@company.com", "hash", "ACTIVE", null);
    insertOauth(1, "NAVER", NAVER_ID);
    insertMember(3, "same@naver.com", "hash", "ACTIVE", null);
    naverReturns(NAVER_ID, "same@naver.com", "네이버이름");

    // When
    JsonNode data = json(naver()).get("data");

    // Then
    assertThat(data.get("status").asText()).isEqualTo("LOGGED_IN");
    assertThat(data.get("member").get("id").asLong()).isEqualTo(1);
  }

  // ---------- 8 ----------

  // 8
  @Test
  void 구글_sub가_네이버_id와_같아도_그_회원으로_로그인되지_않고_SIGNUP_REQUIRED다() throws Exception {
    // Given 구글 sub "X"로 이어진 회원, 네이버 id도 "X"
    insertMember(1, "name@company.com", "hash", "ACTIVE", null);
    insertOauth(1, "GOOGLE", "X");
    naverReturns("X", "other@naver.com", "네이버이름");

    // When
    ResultActions result = naver();

    // Then
    result.andExpect(status().isOk()).andExpect(header().doesNotExist("Set-Cookie"));
    assertThat(json(result).get("data").get("status").asText()).isEqualTo("SIGNUP_REQUIRED");
  }

  // ---------- 9 ----------

  static Stream<Arguments> 빈_입력() {
    List<Arguments> list = new ArrayList<>();
    for (String field : List.of("code", "state")) {
      for (String mode : List.of("null", "키 없음", "빈 문자열", "공백")) {
        list.add(Arguments.of(field, mode));
      }
    }
    return list.stream();
  }

  // 9
  @ParameterizedTest(name = "{0} {1}")
  @MethodSource("빈_입력")
  void code나_state가_비었으면_400_INVALID_INPUT이고_네이버를_부르지_않는다(String field, String mode)
      throws Exception {
    // Given
    Map<String, Object> body = new HashMap<>();
    body.put("code", CODE);
    body.put("state", STATE);
    switch (mode) {
      case "null" -> body.put(field, null);
      case "키 없음" -> body.remove(field);
      case "빈 문자열" -> body.put(field, "");
      default -> body.put(field, "   ");
    }

    // When
    ResultActions result =
        mockMvc.perform(
            post("/api/auth/naver")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)));

    // Then
    result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
    verifyNoInteractions(naverClient);
  }

  // 9
  @Test
  void 본문이_없으면_400_INVALID_INPUT이고_네이버를_부르지_않는다() throws Exception {
    // When
    ResultActions result =
        mockMvc.perform(post("/api/auth/naver").contentType(MediaType.APPLICATION_JSON));

    // Then
    result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
    verifyNoInteractions(naverClient);
  }

  // 9
  @Test
  void JSON이_깨졌으면_400_INVALID_INPUT이고_네이버를_부르지_않는다() throws Exception {
    // When
    ResultActions result =
        mockMvc.perform(
            post("/api/auth/naver")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\": \"abc\", "));

    // Then
    result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
    verifyNoInteractions(naverClient);
  }

  // ---------- 10 ----------

  static Stream<Arguments> 네이버_실패() {
    return Stream.of(
        Arguments.of(ErrorCode.NAVER_AUTH_FAILED, 400),
        Arguments.of(ErrorCode.NAVER_EMAIL_NOT_PROVIDED, 400),
        Arguments.of(ErrorCode.NAVER_UNAVAILABLE, 503));
  }

  // 10
  @ParameterizedTest(name = "{0}")
  @MethodSource("네이버_실패")
  void 네이버_확인이_실패하면_그_코드와_상태_그대로_돌려준다(ErrorCode errorCode, int httpStatus) throws Exception {
    // Given
    given(naverClient.verify(CODE, STATE)).willThrow(new BusinessException(errorCode));

    // When
    ResultActions result = naver();

    // Then
    result
        .andExpect(status().is(httpStatus))
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value(errorCode.name()));
    verify(naverClient).verify(CODE, STATE);
  }

  // 10
  @ParameterizedTest(name = "{0}")
  @MethodSource("네이버_실패")
  void 네이버_확인이_실패하면_쿠키가_없다(ErrorCode errorCode, int httpStatus) throws Exception {
    // Given
    given(naverClient.verify(CODE, STATE)).willThrow(new BusinessException(errorCode));

    // When
    ResultActions result = naver();

    // Then
    result.andExpect(status().is(httpStatus)).andExpect(header().doesNotExist("Set-Cookie"));
  }

  // ---------- 12 ----------

  // 12
  @Test
  void SIGNUP_REQUIRED를_한_번_내도_로그에_확인표_code_state_이메일이_없다() throws Exception {
    // Given
    naverReturns("naver-new", "logleak@naver.com", "네이버이름");
    Logger root = (Logger) LoggerFactory.getLogger(Logger.ROOT_LOGGER_NAME);
    ListAppender<ILoggingEvent> appender = new ListAppender<>();
    appender.start();
    root.addAppender(appender);
    try {
      // When
      ResultActions result = naver();

      // Then 먼저 200 SIGNUP_REQUIRED인지 확인해 로그가 비어서 통과하는 일을 막는다
      result.andExpect(status().isOk());
      JsonNode data = json(result).get("data");
      assertThat(data.get("status").asText()).isEqualTo("SIGNUP_REQUIRED");
      String ticket = data.get("ticket").asText();
      List<String> logs = new ArrayList<>();
      for (ILoggingEvent event : appender.list) {
        logs.add(event.getFormattedMessage());
        for (IThrowableProxy t = event.getThrowableProxy(); t != null; t = t.getCause()) {
          logs.add(String.valueOf(t.getMessage()));
        }
      }
      assertThat(String.join("\n", logs))
          .doesNotContain(ticket)
          .doesNotContain(CODE)
          .doesNotContain(STATE)
          .doesNotContain("logleak@naver.com");
    } finally {
      root.detachAppender(appender);
    }
  }

  // ---------- 13 ----------

  // 13
  @Test
  void ErrorCode에_네이버_충돌과_확인표_오류가_정해진_상태와_문구로_있다() {
    // Then
    assertThat(ErrorCode.NAVER_ACCOUNT_CONFLICT.getStatus().value()).isEqualTo(409);
    assertThat(ErrorCode.NAVER_ACCOUNT_CONFLICT.getDefaultMessage())
        .isEqualTo("이미 연결된 네이버 계정이 있어요");
    assertThat(ErrorCode.INVALID_NAVER_TICKET.getStatus().value()).isEqualTo(400);
    assertThat(ErrorCode.INVALID_NAVER_TICKET.getDefaultMessage())
        .isEqualTo("시간이 지났어요. 네이버 로그인을 다시 해 주세요");
  }
}
