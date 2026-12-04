package com.ssafy.bidalarm.member.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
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
import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.auth.GoogleTicket;
import com.ssafy.bidalarm.global.auth.GoogleTicketProvider;
import com.ssafy.bidalarm.global.auth.GoogleTicketProvider.Purpose;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.client.GoogleAccount;
import com.ssafy.bidalarm.member.client.GoogleClient;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * FR-USER-10.2 구글 로그인 API. H2 + 움직이는 KST 시계(2026-12-03 12:00) + 가짜 GoogleClient. 실제 구글에는 접속하지 않는다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class GoogleLoginTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final Instant T1200 = Instant.parse("2026-12-03T03:00:00Z");
  private static final String CODE = "auth-code-secret-777";
  private static final String NONCE = "nonce-abc";

  /** 테스트가 시각을 옮길 수 있는 시계. */
  static final class MutableClock extends Clock {
    private volatile Instant instant = T1200;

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

  @MockitoBean GoogleClient googleClient;

  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired JdbcTemplate jdbc;
  @Autowired MutableClock clock;
  @Autowired AccessTokenProvider accessTokenProvider;
  @Autowired GoogleTicketProvider googleTicketProvider;

  @BeforeEach
  void setUp() {
    clean();
    clock.set(T1200);
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM member_oauth");
    jdbc.update("DELETE FROM refresh_token");
    jdbc.update("DELETE FROM member");
    jdbc.update("DELETE FROM company");
  }

  // ---------- 준비 도우미 ----------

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

  private void googleReturns(String sub, String email, String name) {
    given(googleClient.verify(CODE, NONCE)).willReturn(new GoogleAccount(sub, email, name));
  }

  private ResultActions google() throws Exception {
    Map<String, Object> body = new HashMap<>();
    body.put("code", CODE);
    body.put("nonce", NONCE);
    return mockMvc.perform(
        post("/api/auth/google")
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

  private static boolean errorIsNull(JsonNode body) {
    return body.has("error") && body.get("error").isNull();
  }

  private Map<String, Integer> counts() {
    Map<String, Integer> counts = new LinkedHashMap<>();
    for (String table : List.of("company", "member", "member_oauth", "refresh_token")) {
      counts.put(table, jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class));
    }
    return counts;
  }

  // ---------- 1 ----------

  private void givenLinkedActiveMember() {
    insertMember(1, "name@company.com", "ACTIVE", null);
    insertOauth(1, "sub-1");
    googleReturns("sub-1", "other@gmail.com", "구글이름");
  }

  // 1
  @Test
  void 이어진_ACTIVE_회원이면_LOGGED_IN이고_data는_status_accessToken_member_세_키뿐이다() throws Exception {
    // Given sub가 ACTIVE 회원에 이어짐, 구글 이메일은 member.email과 다름
    givenLinkedActiveMember();

    // When
    ResultActions result = google();

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true));
    JsonNode body = json(result);
    assertThat(errorIsNull(body)).isTrue();
    assertThat(keys(body.get("data"))).containsExactlyInAnyOrder("status", "accessToken", "member");
    assertThat(body.get("data").get("status").asText()).isEqualTo("LOGGED_IN");
  }

  // 1
  @Test
  void LOGGED_IN의_member는_로그인_응답과_같은_7칸이고_이메일은_구글_이메일이_아니다() throws Exception {
    // Given
    givenLinkedActiveMember();

    // When
    JsonNode member = json(google()).get("data").get("member");

    // Then
    assertThat(keys(member))
        .containsExactlyInAnyOrder(
            "id", "name", "email", "role", "companyId", "companyName", "admin");
    assertThat(member.get("id").asLong()).isEqualTo(1);
    assertThat(member.get("name").asText()).isEqualTo("홍길동");
    assertThat(member.get("email").asText()).isEqualTo("name@company.com");
    assertThat(member.get("role").asText()).isEqualTo("OWNER");
    assertThat(member.get("companyId").asLong()).isEqualTo(10);
    assertThat(member.get("companyName").asText()).isEqualTo("가나다건설");
    assertThat(member.get("admin").asBoolean()).isFalse();
  }

  // 1
  @Test
  void LOGGED_IN의_accessToken은_실제로_유효하고_회원_회사_역할이_담겨_있다() throws Exception {
    // Given
    givenLinkedActiveMember();

    // When
    String accessToken = json(google()).get("data").get("accessToken").asText();

    // Then
    assertThat(accessTokenProvider.parse(accessToken)).contains(new AuthMember(1L, 10L, "OWNER"));
  }

  // 1
  @Test
  void LOGGED_IN이면_refresh_token_쿠키가_로그인과_같은_속성으로_붙는다() throws Exception {
    // Given
    givenLinkedActiveMember();

    // When
    ResultActions result = google();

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
  void LOGGED_IN이면_refresh_token_행이_그_회원으로_하나_생기고_member_email은_그대로다() throws Exception {
    // Given
    givenLinkedActiveMember();

    // When
    google();

    // Then
    List<Map<String, Object>> rows = jdbc.queryForList("SELECT member_id FROM refresh_token");
    assertThat(rows).hasSize(1);
    assertThat(((Number) rows.get(0).get("member_id")).longValue()).isEqualTo(1);
    assertThat(jdbc.queryForObject("SELECT email FROM member WHERE id = 1", String.class))
        .isEqualTo("name@company.com");
  }

  // 1
  @Test
  void 구글을_부르는_동안에는_트랜잭션이_열려_있지_않다() throws Exception {
    // Given 가짜 구글이 불리는 순간의 트랜잭션 상태를 기록한다
    insertMember(1, "name@company.com", "ACTIVE", null);
    insertOauth(1, "sub-1");
    AtomicReference<Boolean> active = new AtomicReference<>();
    doAnswer(
            invocation -> {
              active.set(TransactionSynchronizationManager.isActualTransactionActive());
              return new GoogleAccount("sub-1", "other@gmail.com", "구글이름");
            })
        .when(googleClient)
        .verify(CODE, NONCE);

    // When
    google();

    // Then
    assertThat(active.get()).isEqualTo(false);
  }

  // ---------- 2 ----------

  private void givenNewGoogleAccount(String name) {
    insertMember(1, "name@company.com", "ACTIVE", null);
    insertOauth(1, "sub-1");
    googleReturns("sub-new", "new@gmail.com", name);
  }

  // 2
  @ParameterizedTest(name = "구글 이름 \"{0}\"")
  @ValueSource(strings = {"홍길동", ""})
  void 처음_온_사람이면_SIGNUP_REQUIRED와_ticket_email_name만_내려간다(String name) throws Exception {
    // Given 이어진 회원도 같은 이메일의 회원도 없음
    givenNewGoogleAccount(name);

    // When
    ResultActions result = google();

    // Then
    result.andExpect(status().isOk());
    JsonNode body = json(result);
    assertThat(errorIsNull(body)).isTrue();
    JsonNode data = body.get("data");
    assertThat(keys(data)).containsExactlyInAnyOrder("status", "ticket", "email", "name");
    assertThat(data.get("status").asText()).isEqualTo("SIGNUP_REQUIRED");
    assertThat(data.get("email").asText()).isEqualTo("new@gmail.com");
    assertThat(data.get("name").asText()).isEqualTo(name);
  }

  // 2
  @Test
  void SIGNUP_REQUIRED의_ticket은_signup_용도로_sub와_이메일이_담겨_있다() throws Exception {
    // Given
    givenNewGoogleAccount("홍길동");

    // When
    String ticket = json(google()).get("data").get("ticket").asText();

    // Then
    assertThat(googleTicketProvider.parse(ticket, Purpose.SIGNUP))
        .contains(new GoogleTicket("sub-new", "new@gmail.com"));
    assertThat(googleTicketProvider.parse(ticket, Purpose.LINK)).isEmpty();
  }

  // 2
  @Test
  void SIGNUP_REQUIRED이면_쿠키가_없고_네_테이블의_행_수가_그대로다() throws Exception {
    // Given
    givenNewGoogleAccount("홍길동");
    Map<String, Integer> before = counts();

    // When
    ResultActions result = google();

    // Then
    result.andExpect(status().isOk()).andExpect(header().doesNotExist("Set-Cookie"));
    assertThat(counts()).isEqualTo(before);
  }

  // ---------- 3 ----------

  private void givenSameEmailActiveMember() {
    insertMember(3, "same@gmail.com", "ACTIVE", null);
    googleReturns("sub-new", "same@gmail.com", "구글이름");
  }

  // 3
  @Test
  void 같은_이메일의_ACTIVE_회원이_있으면_PASSWORD_REQUIRED와_ticket_email만_내려간다() throws Exception {
    // Given 같은 이메일의 ACTIVE 회원, 이어진 구글 없음
    givenSameEmailActiveMember();

    // When
    ResultActions result = google();

    // Then
    result.andExpect(status().isOk());
    JsonNode body = json(result);
    assertThat(errorIsNull(body)).isTrue();
    JsonNode data = body.get("data");
    assertThat(keys(data)).containsExactlyInAnyOrder("status", "ticket", "email");
    assertThat(data.get("status").asText()).isEqualTo("PASSWORD_REQUIRED");
    assertThat(data.get("email").asText()).isEqualTo("same@gmail.com");
  }

  // 3
  @Test
  void PASSWORD_REQUIRED의_ticket은_link_용도로_sub와_이메일이_담겨_있다() throws Exception {
    // Given
    givenSameEmailActiveMember();

    // When
    String ticket = json(google()).get("data").get("ticket").asText();

    // Then
    assertThat(googleTicketProvider.parse(ticket, Purpose.LINK))
        .contains(new GoogleTicket("sub-new", "same@gmail.com"));
    assertThat(googleTicketProvider.parse(ticket, Purpose.SIGNUP)).isEmpty();
  }

  // 3
  @Test
  void PASSWORD_REQUIRED이면_쿠키가_없고_네_테이블의_행_수가_그대로다() throws Exception {
    // Given
    givenSameEmailActiveMember();
    Map<String, Integer> before = counts();

    // When
    ResultActions result = google();

    // Then
    result.andExpect(status().isOk()).andExpect(header().doesNotExist("Set-Cookie"));
    assertThat(counts()).isEqualTo(before);
  }

  // ---------- 4 ----------

  /** 인자: 상황, 이어진 sub 여부, 탈퇴한 날(null이면 NULL), 기대 rejoinableOn(null이면 키 없음). */
  static Stream<Arguments> 탈퇴_회원() {
    return Stream.of(
        Arguments.of("sub로 이어진 INACTIVE", true, "2026-12-03", "2027-01-02"),
        Arguments.of("이메일만 같은 INACTIVE", false, "2026-12-03", "2027-01-02"),
        Arguments.of("30일이 지났지만 안 지워진 회원", false, "2026-10-01", "2026-10-31"),
        Arguments.of("withdrawn_on이 NULL", false, null, null));
  }

  private void givenInactiveMember(boolean linked, String withdrawnOn) {
    if (linked) {
      insertMember(4, "gone@company.com", "INACTIVE", withdrawnOn);
      insertOauth(4, "sub-4");
      googleReturns("sub-4", "other@gmail.com", "구글이름");
    } else {
      insertMember(4, "gone@gmail.com", "INACTIVE", withdrawnOn);
      googleReturns("sub-new", "gone@gmail.com", "구글이름");
    }
  }

  // 4
  @ParameterizedTest(name = "{0}")
  @MethodSource("탈퇴_회원")
  void 탈퇴한_회원이면_WITHDRAWN과_저장된_날짜_더하기_30일을_돌려준다(
      String 상황, boolean linked, String withdrawnOn, String expected) throws Exception {
    // Given
    givenInactiveMember(linked, withdrawnOn);

    // When
    ResultActions result = google();

    // Then
    result.andExpect(status().isOk());
    JsonNode body = json(result);
    assertThat(errorIsNull(body)).isTrue();
    JsonNode data = body.get("data");
    assertThat(data.get("status").asText()).isEqualTo("WITHDRAWN");
    if (expected == null) {
      assertThat(keys(data)).containsExactly("status");
    } else {
      assertThat(keys(data)).containsExactlyInAnyOrder("status", "rejoinableOn");
      assertThat(data.get("rejoinableOn").asText()).isEqualTo(expected);
    }
  }

  // 4
  @ParameterizedTest(name = "{0}")
  @MethodSource("탈퇴_회원")
  void WITHDRAWN이면_쿠키가_없고_네_테이블의_행_수가_그대로다(
      String 상황, boolean linked, String withdrawnOn, String expected) throws Exception {
    // Given
    givenInactiveMember(linked, withdrawnOn);
    Map<String, Integer> before = counts();

    // When
    ResultActions result = google();

    // Then
    result.andExpect(status().isOk()).andExpect(header().doesNotExist("Set-Cookie"));
    assertThat(counts()).isEqualTo(before);
  }

  // ---------- 5 ----------

  // 5
  @Test
  void sub로_이어진_회원이_ACTIVE면_이메일이_같은_다른_ACTIVE_회원이_있어도_이어진_회원으로_LOGGED_IN이다() throws Exception {
    // Given 이어진 회원 1(ACTIVE), 구글 이메일은 다른 ACTIVE 회원 3과 같음
    insertMember(1, "name@company.com", "ACTIVE", null);
    insertOauth(1, "sub-1");
    insertMember(3, "same@gmail.com", "ACTIVE", null);
    googleReturns("sub-1", "same@gmail.com", "구글이름");

    // When
    JsonNode data = json(google()).get("data");

    // Then
    assertThat(data.get("status").asText()).isEqualTo("LOGGED_IN");
    assertThat(data.get("member").get("id").asLong()).isEqualTo(1);
  }

  // 5
  @Test
  void sub로_이어진_회원이_INACTIVE면_이메일이_같은_ACTIVE_회원이_있어도_WITHDRAWN이다() throws Exception {
    // Given 이어진 회원 4(INACTIVE), 구글 이메일은 다른 ACTIVE 회원 3과 같음
    insertMember(4, "gone@company.com", "INACTIVE", "2026-12-03");
    insertOauth(4, "sub-4");
    insertMember(3, "same@gmail.com", "ACTIVE", null);
    googleReturns("sub-4", "same@gmail.com", "구글이름");

    // When
    JsonNode data = json(google()).get("data");

    // Then
    assertThat(data.get("status").asText()).isEqualTo("WITHDRAWN");
    assertThat(data.get("rejoinableOn").asText()).isEqualTo("2027-01-02");
  }

  // ---------- 6 ----------

  private void givenSameEmailMemberLinkedToOtherGoogle() {
    insertMember(3, "same@gmail.com", "ACTIVE", null);
    insertOauth(3, "other-sub");
    googleReturns("sub-new", "same@gmail.com", "구글이름");
  }

  // 6
  @Test
  void 같은_이메일의_ACTIVE_회원이_다른_구글_계정과_이어져_있으면_409_GOOGLE_ACCOUNT_CONFLICT다() throws Exception {
    // Given
    givenSameEmailMemberLinkedToOtherGoogle();

    // When
    ResultActions result = google();

    // Then
    result
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("GOOGLE_ACCOUNT_CONFLICT"))
        .andExpect(jsonPath("$.error.message").value("이미 연결된 구글 계정이 있어요"));
  }

  // 6
  @Test
  void GOOGLE_ACCOUNT_CONFLICT이면_쿠키가_없고_네_테이블의_행_수가_그대로다() throws Exception {
    // Given
    givenSameEmailMemberLinkedToOtherGoogle();
    Map<String, Integer> before = counts();

    // When
    ResultActions result = google();

    // Then
    result.andExpect(status().isConflict()).andExpect(header().doesNotExist("Set-Cookie"));
    assertThat(counts()).isEqualTo(before);
  }

  // ---------- 7 (보호 API) ----------

  // 7
  @ParameterizedTest
  @EnumSource(Purpose.class)
  void 확인표를_Access_자리에_넣으면_보호_API가_401이다(Purpose purpose) throws Exception {
    // Given 서버가 만든 확인표
    String ticket = googleTicketProvider.issue(purpose, "sub-1", "a@gmail.com");

    // When
    ResultActions result =
        mockMvc.perform(get("/api/members/me").header("Authorization", "Bearer " + ticket));

    // Then
    result.andExpect(status().isUnauthorized());
  }

  // ---------- 8 ----------

  /** 인자: 비우는 칸, 값 상태. */
  static Stream<Arguments> 빈_입력() {
    List<Arguments> list = new ArrayList<>();
    for (String field : List.of("code", "nonce")) {
      for (String mode : List.of("null", "키 없음", "빈 문자열", "공백뿐")) {
        list.add(Arguments.of(field, mode));
      }
    }
    return list.stream();
  }

  // 8
  @ParameterizedTest(name = "{0} {1}")
  @MethodSource("빈_입력")
  void code나_nonce가_비었으면_400_INVALID_INPUT이고_구글을_부르지_않는다(String field, String mode)
      throws Exception {
    // Given 한 칸만 비운 본문
    Map<String, Object> body = new HashMap<>();
    body.put("code", CODE);
    body.put("nonce", NONCE);
    switch (mode) {
      case "null" -> body.put(field, null);
      case "키 없음" -> body.remove(field);
      case "빈 문자열" -> body.put(field, "");
      default -> body.put(field, "   ");
    }

    // When
    ResultActions result =
        mockMvc.perform(
            post("/api/auth/google")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)));

    // Then
    result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
    verifyNoInteractions(googleClient);
  }

  // 8
  @Test
  void 본문이_없으면_400_INVALID_INPUT이고_구글을_부르지_않는다() throws Exception {
    // Given 본문 없음
    // When
    ResultActions result =
        mockMvc.perform(post("/api/auth/google").contentType(MediaType.APPLICATION_JSON));

    // Then
    result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
    verifyNoInteractions(googleClient);
  }

  // 8
  @Test
  void JSON이_깨졌으면_400_INVALID_INPUT이고_구글을_부르지_않는다() throws Exception {
    // Given 깨진 JSON
    // When
    ResultActions result =
        mockMvc.perform(
            post("/api/auth/google")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\": \"abc\", "));

    // Then
    result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
    verifyNoInteractions(googleClient);
  }

  // ---------- 9 ----------

  static Stream<Arguments> 구글_실패() {
    return Stream.of(
        Arguments.of(ErrorCode.GOOGLE_AUTH_FAILED, 400),
        Arguments.of(ErrorCode.GOOGLE_EMAIL_NOT_VERIFIED, 400),
        Arguments.of(ErrorCode.GOOGLE_UNAVAILABLE, 503));
  }

  // 9
  @ParameterizedTest(name = "{0}")
  @MethodSource("구글_실패")
  void 구글_확인이_실패하면_그_코드와_상태_그대로_돌려준다(ErrorCode errorCode, int httpStatus) throws Exception {
    // Given 10.1이 실패
    given(googleClient.verify(CODE, NONCE)).willThrow(new BusinessException(errorCode));

    // When
    ResultActions result = google();

    // Then
    result
        .andExpect(status().is(httpStatus))
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value(errorCode.name()));
    verify(googleClient).verify(CODE, NONCE);
  }

  // 9
  @ParameterizedTest(name = "{0}")
  @MethodSource("구글_실패")
  void 구글_확인이_실패하면_쿠키가_없고_네_테이블의_행_수가_그대로다(ErrorCode errorCode, int httpStatus) throws Exception {
    // Given
    insertMember(1, "name@company.com", "ACTIVE", null);
    insertOauth(1, "sub-1");
    given(googleClient.verify(CODE, NONCE)).willThrow(new BusinessException(errorCode));
    Map<String, Integer> before = counts();

    // When
    ResultActions result = google();

    // Then
    result.andExpect(status().is(httpStatus)).andExpect(header().doesNotExist("Set-Cookie"));
    assertThat(counts()).isEqualTo(before);
  }

  // 9
  @Test
  void SIGNUP_REQUIRED를_한_번_내도_로그에_확인표_code_이메일이_없다() throws Exception {
    // Given 앱의 기본 로그 수준 그대로, root에 ListAppender를 붙인다
    googleReturns("sub-new", "logleak@gmail.com", "구글이름");
    Logger root = (Logger) LoggerFactory.getLogger(Logger.ROOT_LOGGER_NAME);
    ListAppender<ILoggingEvent> appender = new ListAppender<>();
    appender.start();
    root.addAppender(appender);
    try {
      // When
      ResultActions result = google();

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
          .doesNotContain("logleak@gmail.com");
    } finally {
      root.detachAppender(appender);
    }
  }

  // ---------- 10 ----------

  private void insertTwoMembersWithDifferentGoogle() {
    insertMember(1, "a@company.com", "ACTIVE", null);
    insertMember(2, "b@company.com", "ACTIVE", null);
    insertOauth(1, "sub-1");
    insertOauth(2, "sub-2");
  }

  // 10
  @Test
  void 같은_구글_계정을_두_번_저장하면_UNIQUE로_실패하고_서로_다른_계정은_저장된다() {
    // Given 서로 다른 회원이 서로 다른 구글 계정을 갖는 정상 저장
    insertTwoMembersWithDifferentGoogle();
    assertThat(counts().get("member_oauth")).isEqualTo(2);

    // When 회원 2가 이미 쓰인 구글 계정(sub-1)을 또 저장
    // Then
    assertThatThrownBy(() -> insertOauth(2, "sub-1")).isInstanceOf(DuplicateKeyException.class);
  }

  // 10
  @Test
  void 한_회원에_구글_계정을_둘_저장하면_UNIQUE로_실패하고_서로_다른_계정은_저장된다() {
    // Given 서로 다른 회원이 서로 다른 구글 계정을 갖는 정상 저장
    insertTwoMembersWithDifferentGoogle();
    assertThat(counts().get("member_oauth")).isEqualTo(2);

    // When 회원 1이 두 번째 구글 계정(sub-3)을 저장
    // Then
    assertThatThrownBy(() -> insertOauth(1, "sub-3")).isInstanceOf(DuplicateKeyException.class);
  }

  // 10
  @Test
  void 회원을_지우면_그_회원의_member_oauth_행도_없어진다() {
    // Given
    insertTwoMembersWithDifferentGoogle();

    // When
    jdbc.update("DELETE FROM member WHERE id = 1");

    // Then
    assertThat(
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM member_oauth WHERE member_id = 1", Integer.class))
        .isZero();
    assertThat(
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM member_oauth WHERE member_id = 2", Integer.class))
        .isEqualTo(1);
  }
}
