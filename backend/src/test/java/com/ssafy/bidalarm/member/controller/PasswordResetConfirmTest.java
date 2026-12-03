package com.ssafy.bidalarm.member.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.member.service.PasswordResetTokenService;
import jakarta.servlet.http.Cookie;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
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
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

/**
 * FR-USER-08.5 새 비밀번호 저장. API를 실제로 부르고(H2) JavaMailSender만 가짜로 바꾼다. 김철수(1)·이영희(2) ACTIVE, 박탈퇴(3)
 * INACTIVE. 바꿀 수 있는 KST 시계, 시작 2026-12-03 12:00:00.
 */
@SpringBootTest(
    properties = {"spring.mail.username=noreply@a.com", "spring.mail.password=fake-app-password"})
@AutoConfigureMockMvc
class PasswordResetConfirmTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final Instant NOON = Instant.parse("2026-12-03T03:00:00Z");
  private static final String CONFIRM = "/api/auth/password-reset/confirm";
  private static final String PASSWORD = "abcd1234";
  private static final String NEW_PASSWORD = "newpass99";
  private static final String INVALID_TOKEN_MSG = "링크가 만료되었거나 이미 사용됐어요";
  private static final String PASSWORD_MSG = "비밀번호는 8~64자, 영문과 숫자를 포함해야 해요";
  private static final String SAME_MSG = "이전과 다른 비밀번호를 입력해 주세요";
  private static final int THREADS = 5;
  private static final int WAIT_SECONDS = 30;

  /** 테스트가 시각을 옮길 수 있는 시계. */
  static final class MutableClock extends Clock {
    private volatile Instant instant = NOON;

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

  @MockitoBean JavaMailSender mailSender;

  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired JdbcTemplate jdbc;
  @Autowired MutableClock clock;
  @Autowired PasswordResetTokenService tokenService;
  @Autowired PasswordEncoder passwordEncoder;

  @BeforeEach
  void setUp() {
    clean();
    clock.set(NOON);
    when(mailSender.createMimeMessage())
        .thenAnswer(inv -> new JavaMailSenderImpl().createMimeMessage());
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    insertMember(1, "kim@a.com", "김철수", "ACTIVE");
    insertMember(2, "lee@a.com", "이영희", "ACTIVE");
    insertMember(3, "park@a.com", "박탈퇴", "INACTIVE");
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM password_reset_token");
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
        passwordEncoder.encode(PASSWORD),
        name,
        status);
  }

  private ResultActions confirm(String token, String newPassword) throws Exception {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("token", token);
    body.put("newPassword", newPassword);
    return mockMvc.perform(
        post(CONFIRM)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(body)));
  }

  private ResultActions login(String email, String password) throws Exception {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("email", email);
    body.put("password", password);
    return mockMvc.perform(
        post("/api/auth/login")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(body)));
  }

  /** 로그인해서 Refresh 쿠키 원문을 얻는다. */
  private String loginCookie(String email, String password) throws Exception {
    MvcResult r = login(email, password).andExpect(status().isOk()).andReturn();
    Cookie cookie = r.getResponse().getCookie("refresh_token");
    assertThat(cookie).as("refresh_token 쿠키").isNotNull();
    return cookie.getValue();
  }

  private ResultActions refresh(String raw) throws Exception {
    return mockMvc.perform(post("/api/auth/refresh").cookie(new Cookie("refresh_token", raw)));
  }

  private void 무효_토큰_400(ResultActions r) throws Exception {
    r.andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_RESET_TOKEN"))
        .andExpect(jsonPath("$.error.message").value(INVALID_TOKEN_MSG));
  }

  private void 입력_400(ResultActions r, String message) throws Exception {
    r.andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"))
        .andExpect(jsonPath("$.error.message").value(message));
  }

  private String passwordHash(long memberId) {
    return jdbc.queryForObject(
        "SELECT password_hash FROM member WHERE id = ?", String.class, memberId);
  }

  private List<String> refreshHashes(long memberId) {
    return jdbc.queryForList(
        "SELECT token_hash FROM refresh_token WHERE member_id = ? ORDER BY token_hash",
        String.class,
        memberId);
  }

  private int tokenRowsOf(long memberId) {
    return jdbc.queryForObject(
        "SELECT COUNT(*) FROM password_reset_token WHERE member_id = ?", Integer.class, memberId);
  }

  private void insertRefreshRow(long memberId, String hash) {
    jdbc.update(
        "INSERT INTO refresh_token (member_id, token_hash, expires_at) VALUES (?, ?, ?)",
        memberId,
        hash,
        LocalDateTime.of(2026, 12, 10, 10, 0, 0));
  }

  // 1
  @Test
  void 유효한_토큰으로_새_비밀번호를_저장하면_김철수의_로그인과_토큰이_정리되고_이영희는_그대로다() throws Exception {
    // Given 김철수가 기기 두 대에 로그인했고 토큰을 받음, 이영희도 로그인했고 토큰이 있음
    String deviceA = loginCookie("kim@a.com", PASSWORD);
    String deviceB = loginCookie("kim@a.com", PASSWORD);
    String leeCookie = loginCookie("lee@a.com", PASSWORD);
    String kimToken = tokenService.issue(1L);
    String leeToken = tokenService.issue(2L);

    // When 김철수 토큰으로 새 비밀번호 저장
    MvcResult result = confirm(kimToken, NEW_PASSWORD).andExpect(status().isOk()).andReturn();

    // Then 200, data null, 쿠키 없음
    JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
    assertThat(json.get("success").asBoolean()).isTrue();
    assertThat(json.has("data")).isTrue();
    assertThat(json.get("data").isNull()).isTrue();
    assertThat(result.getResponse().getHeader("Set-Cookie")).isNull();
    // 새 비밀번호로 로그인 200, 옛것은 401
    login("kim@a.com", NEW_PASSWORD).andExpect(status().isOk());
    login("kim@a.com", PASSWORD)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("INVALID_CREDENTIALS"));
    // 두 기기의 재발급 401
    refresh(deviceA).andExpect(status().isUnauthorized());
    refresh(deviceB).andExpect(status().isUnauthorized());
    // 김철수 토큰 행이 없고 바로 다시 요청하면 200
    assertThat(tokenRowsOf(1)).isZero();
    mockMvc
        .perform(
            post("/api/auth/password-reset/request")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"kim@a.com\"}"))
        .andExpect(status().isOk());
    // 이영희의 재발급 200, 토큰 유효
    refresh(leeCookie).andExpect(status().isOk());
    assertThat(tokenService.findMemberId(leeToken)).contains(2L);
  }

  // 2
  @Test
  void 이미_쓴_토큰으로_다른_비밀번호를_저장하면_400이고_첫_비밀번호가_유지된다() throws Exception {
    // Given 토큰을 이미 한 번 씀
    String token = tokenService.issue(1L);
    confirm(token, NEW_PASSWORD).andExpect(status().isOk());

    // When 같은 토큰으로 다른 비밀번호 저장
    ResultActions second = confirm(token, "other1234");

    // Then
    무효_토큰_400(second);
    login("kim@a.com", NEW_PASSWORD).andExpect(status().isOk());
    login("kim@a.com", "other1234").andExpect(status().isUnauthorized());
  }

  // 3
  @Test
  void 같은_토큰으로_동시에_5번_저장하면_하나만_200이고_성공한_비밀번호로만_로그인된다() throws Exception {
    // Given 아직 안 쓴 토큰
    String token = tokenService.issue(1L);
    List<String> passwords = new ArrayList<>();
    for (int i = 1; i <= THREADS; i++) {
      passwords.add("newpass0" + i);
    }

    // When 스레드 5개를 출발선에 세우고 동시에 각각 다른 비밀번호로 저장
    ExecutorService pool = Executors.newFixedThreadPool(THREADS);
    List<Integer> statuses = new ArrayList<>();
    List<String> bodies = new ArrayList<>();
    try {
      CountDownLatch ready = new CountDownLatch(THREADS);
      CountDownLatch start = new CountDownLatch(1);
      List<Future<MvcResult>> futures = new ArrayList<>();
      for (String password : passwords) {
        Callable<MvcResult> task =
            () -> {
              ready.countDown();
              if (!start.await(WAIT_SECONDS, TimeUnit.SECONDS)) {
                throw new IllegalStateException("출발 신호를 받지 못했어요");
              }
              return confirm(token, password).andReturn();
            };
        futures.add(pool.submit(task));
      }
      assertThat(ready.await(WAIT_SECONDS, TimeUnit.SECONDS)).as("스레드 준비").isTrue();
      start.countDown();
      for (Future<MvcResult> f : futures) {
        MvcResult r = f.get(WAIT_SECONDS, TimeUnit.SECONDS);
        statuses.add(r.getResponse().getStatus());
        bodies.add(r.getResponse().getContentAsString());
      }
    } finally {
      pool.shutdownNow();
      pool.awaitTermination(WAIT_SECONDS, TimeUnit.SECONDS);
    }

    // Then 200 하나, 400 INVALID_RESET_TOKEN 넷
    assertThat(statuses).hasSize(THREADS);
    assertThat(statuses.stream().filter(s -> s == 200).count()).isEqualTo(1);
    assertThat(statuses.stream().filter(s -> s == 400).count()).isEqualTo(THREADS - 1);
    for (int i = 0; i < THREADS; i++) {
      if (statuses.get(i) == 400) {
        assertThat(objectMapper.readTree(bodies.get(i)).at("/error/code").asText())
            .isEqualTo("INVALID_RESET_TOKEN");
      }
    }
    // 성공한 비밀번호로만 로그인됨
    for (int i = 0; i < THREADS; i++) {
      int expected = statuses.get(i) == 200 ? 200 : 401;
      login("kim@a.com", passwords.get(i)).andExpect(status().is(expected));
    }
  }

  // 4
  @ParameterizedTest(name = "{0}에 저장하면 {1}")
  @MethodSource("expiryBoundary")
  void 발급_30분_경계에서_29분_59초는_성공이고_30분_0초는_400이다(String at, int expected) throws Exception {
    // Given 12:00:00에 발급
    String token = tokenService.issue(1L);

    // When
    clock.set(Instant.parse(at));
    ResultActions result = confirm(token, NEW_PASSWORD);

    // Then
    if (expected == 200) {
      result.andExpect(status().isOk());
    } else {
      무효_토큰_400(result);
    }
  }

  static Stream<Arguments> expiryBoundary() {
    return Stream.of(
        Arguments.of("2026-12-03T03:29:59Z", 200), Arguments.of("2026-12-03T03:30:00Z", 400));
  }

  // 5
  @ParameterizedTest(name = "토큰이 {0}")
  @ValueSource(strings = {"null", "빈 문자열", "없는 값", "새 요청으로 무효가 된 값"})
  void 토큰이_없거나_틀리거나_무효면_400이고_비밀번호와_Refresh가_그대로다(String kind) throws Exception {
    // Given 김철수의 Refresh 행 둘과 토큰
    insertRefreshRow(1, "hash-a");
    insertRefreshRow(1, "hash-b");
    String oldToken = tokenService.issue(1L);
    String hashBefore = passwordHash(1);
    String token =
        switch (kind) {
          case "null" -> null;
          case "빈 문자열" -> "";
          case "없는 값" -> "no-such-token";
          default -> {
            clock.set(Instant.parse("2026-12-03T03:01:00Z"));
            tokenService.issue(1L);
            yield oldToken;
          }
        };

    // When
    ResultActions result = confirm(token, NEW_PASSWORD);

    // Then
    무효_토큰_400(result);
    assertThat(passwordHash(1)).isEqualTo(hashBefore);
    assertThat(refreshHashes(1)).containsExactly("hash-a", "hash-b");
  }

  // 6
  @ParameterizedTest(name = "{0} / 맞는 토큰={1}")
  @MethodSource("badPasswords")
  void 새_비밀번호가_규칙을_어기면_토큰이_맞든_틀리든_400이고_토큰은_남는다(String label, boolean validToken, String password)
      throws Exception {
    // Given 김철수의 유효한 토큰
    String issued = tokenService.issue(1L);
    String token = validToken ? issued : "no-such-token";
    if ("7자".equals(label)) {
      assertThat(password).hasSize(7);
    }
    String hashBefore = passwordHash(1);

    // When
    ResultActions result = confirm(token, password);

    // Then
    입력_400(result, PASSWORD_MSG);
    assertThat(tokenService.findMemberId(issued)).contains(1L);
    assertThat(passwordHash(1)).isEqualTo(hashBefore);
  }

  static Stream<Arguments> badPasswords() {
    String[][] cases = {
      {"null", null}, {"7자", "abcd123"}, {"숫자 없음", "abcdefgh"}, {"한글 포함", "abcd1234가"}
    };
    List<Arguments> list = new ArrayList<>();
    for (String[] c : cases) {
      list.add(Arguments.of(c[0], true, c[1]));
      list.add(Arguments.of(c[0], false, c[1]));
    }
    return list.stream();
  }

  // 7
  @Test
  void 지금_비밀번호와_같으면_400이고_토큰은_남아_같은_링크로_다른_비밀번호를_저장하면_200이다() throws Exception {
    // Given 김철수의 Refresh 행과 유효한 토큰
    insertRefreshRow(1, "hash-a");
    String token = tokenService.issue(1L);
    String hashBefore = passwordHash(1);

    // When 지금 비밀번호와 같은 값으로 저장
    ResultActions same = confirm(token, PASSWORD);

    // Then 400, 토큰·비밀번호·Refresh 그대로
    입력_400(same, SAME_MSG);
    assertThat(tokenService.findMemberId(token)).contains(1L);
    assertThat(passwordHash(1)).isEqualTo(hashBefore);
    assertThat(refreshHashes(1)).containsExactly("hash-a");

    // When 같은 토큰으로 다른 비밀번호 저장
    ResultActions other = confirm(token, NEW_PASSWORD);

    // Then 200
    other.andExpect(status().isOk());
  }

  // 8
  @ParameterizedTest(name = "탈퇴 회원에게 {0}으로 저장")
  @ValueSource(strings = {"다른 비밀번호", "지금과 같은 비밀번호"})
  void 탈퇴한_회원의_토큰은_400이고_비밀번호가_그대로다(String kind) throws Exception {
    // Given 박탈퇴의 토큰
    String token = tokenService.issue(3L);
    String hashBefore = passwordHash(3);
    String password = kind.startsWith("다른") ? NEW_PASSWORD : PASSWORD;

    // When
    ResultActions result = confirm(token, password);

    // Then
    무효_토큰_400(result);
    assertThat(passwordHash(3)).isEqualTo(hashBefore);
  }

  // 10
  @ParameterizedTest(name = "{0}")
  @ValueSource(strings = {"본문 없음", "JSON 깨짐"})
  void 본문이_없거나_JSON이_깨지면_400_INVALID_INPUT이다(String kind) throws Exception {
    // Given
    var request = post(CONFIRM).contentType(MediaType.APPLICATION_JSON);
    if (kind.equals("JSON 깨짐")) {
      request = request.content("{\"token\": \"abc\", \"newPassword\": ");
    }

    // When
    ResultActions result = mockMvc.perform(request);

    // Then
    result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }
}
