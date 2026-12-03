package com.ssafy.bidalarm.member.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.member.service.PasswordResetTokenService;
import jakarta.mail.Message;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * FR-USER-08.4 재설정 요청 반복 제한(60초)·동시 요청·발송 실패. 08.3과 같은 환경(H2 + 가짜 JavaMailSender + 바꿀 수 있는 KST 시계,
 * 시작 2026-12-03 12:00:00). 김철수(1)·이영희(3) ACTIVE, 박탈퇴(2) INACTIVE.
 */
@SpringBootTest(
    properties = {"spring.mail.username=noreply@a.com", "spring.mail.password=fake-app-password"})
@AutoConfigureMockMvc
class PasswordResetLimitTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final Instant NOON = Instant.parse("2026-12-03T03:00:00Z");
  private static final Instant NOON_59_999 = Instant.parse("2026-12-03T03:00:59.999Z");
  private static final Instant NOON_30 = Instant.parse("2026-12-03T03:00:30Z");
  private static final Instant NOON_01_00 = Instant.parse("2026-12-03T03:01:00Z");
  private static final String URL = "/api/auth/password-reset/request";
  private static final String LIMIT_MESSAGE = "잠시 후 다시 요청해 주세요";
  private static final Pattern LINK_TOKEN =
      Pattern.compile("reset-password\\?token=([A-Za-z0-9_-]+)");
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

  @BeforeEach
  void setUp() {
    clean();
    clock.set(NOON);
    when(mailSender.createMimeMessage())
        .thenAnswer(inv -> new JavaMailSenderImpl().createMimeMessage());
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    insertMember(1, "kim@a.com", "김철수", "ACTIVE");
    insertMember(2, "park@a.com", "박탈퇴", "INACTIVE");
    insertMember(3, "lee@a.com", "이영희", "ACTIVE");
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
            + " VALUES (?, 10, ?, 'unused-hash', ?, 'OWNER', ?)",
        id,
        email,
        name,
        status);
  }

  private ResultActions requestEmail(String email) throws Exception {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("email", email);
    return mockMvc.perform(
        post(URL)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(body)));
  }

  private String bodyOf(ResultActions r) throws Exception {
    return r.andReturn().getResponse().getContentAsString();
  }

  private void 제한_429(ResultActions r) throws Exception {
    r.andExpect(status().isTooManyRequests())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("TOO_MANY_REQUESTS"))
        .andExpect(jsonPath("$.error.message").value(LIMIT_MESSAGE));
  }

  private int tokenRows() {
    return jdbc.queryForObject("SELECT COUNT(*) FROM password_reset_token", Integer.class);
  }

  private int tokenRowsOf(long memberId) {
    return jdbc.queryForObject(
        "SELECT COUNT(*) FROM password_reset_token WHERE member_id = ?", Integer.class, memberId);
  }

  private List<MimeMessage> sentMails(int times) {
    ArgumentCaptor<MimeMessage> captor = ArgumentCaptor.forClass(MimeMessage.class);
    verify(mailSender, times(times)).send(captor.capture());
    return captor.getAllValues();
  }

  private static String tokenIn(MimeMessage mail) throws Exception {
    Matcher m = LINK_TOKEN.matcher((String) mail.getContent());
    assertThat(m.find()).as("메일 본문에 재설정 링크가 있어야 해요").isTrue();
    return m.group(1);
  }

  private static String recipient(MimeMessage mail) throws Exception {
    assertThat(mail.getRecipients(Message.RecipientType.TO)).hasSize(1);
    return ((InternetAddress) mail.getRecipients(Message.RecipientType.TO)[0]).getAddress();
  }

  private static String sha256(String raw) throws Exception {
    return HexFormat.of()
        .formatHex(
            MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8)));
  }

  /** 스레드 5개를 출발선에 세운 뒤 한꺼번에 김철수 요청을 보내고 상태 코드를 모은다. */
  private List<Integer> requestConcurrently() throws Exception {
    ExecutorService pool = Executors.newFixedThreadPool(THREADS);
    try {
      CountDownLatch ready = new CountDownLatch(THREADS);
      CountDownLatch start = new CountDownLatch(1);
      List<Future<Integer>> futures = new ArrayList<>();
      for (int i = 0; i < THREADS; i++) {
        Callable<Integer> task =
            () -> {
              ready.countDown();
              if (!start.await(WAIT_SECONDS, TimeUnit.SECONDS)) {
                throw new IllegalStateException("출발 신호를 받지 못했어요");
              }
              return requestEmail("kim@a.com").andReturn().getResponse().getStatus();
            };
        futures.add(pool.submit(task));
      }
      assertThat(ready.await(WAIT_SECONDS, TimeUnit.SECONDS)).as("스레드 준비").isTrue();
      start.countDown();
      List<Integer> statuses = new ArrayList<>();
      for (Future<Integer> f : futures) {
        statuses.add(f.get(WAIT_SECONDS, TimeUnit.SECONDS));
      }
      return statuses;
    } finally {
      pool.shutdownNow();
      pool.awaitTermination(WAIT_SECONDS, TimeUnit.SECONDS);
    }
  }

  private void 하나만_200이고_나머지는_429(List<Integer> statuses) {
    assertThat(statuses).hasSize(THREADS);
    assertThat(statuses.stream().filter(s -> s == 200).count()).isEqualTo(1);
    assertThat(statuses.stream().filter(s -> s == 429).count()).isEqualTo(THREADS - 1);
  }

  // 1
  @Test
  void 같은_회원은_60초_안에_다시_요청하면_429이고_60초가_되면_새_토큰만_유효하다() throws Exception {
    // Given 김철수가 12:00:00에 요청함
    requestEmail("kim@a.com").andExpect(status().isOk());

    // When 12:00:59.999에 다시 요청
    clock.set(NOON_59_999);
    ResultActions early = requestEmail("kim@a.com");

    // Then 429이고 메일이 더 나가지 않으며 첫 토큰이 유효
    제한_429(early);
    String first = tokenIn(sentMails(1).get(0));
    assertThat(tokenService.findMemberId(first)).contains(1L);

    // When 12:01:00.000에 다시 요청
    clock.set(NOON_01_00);
    ResultActions onTime = requestEmail("kim@a.com");

    // Then 200이고 새 토큰만 유효
    onTime.andExpect(status().isOk());
    List<MimeMessage> mails = sentMails(2);
    String second = tokenIn(mails.get(1));
    assertThat(tokenService.findMemberId(first)).isEmpty();
    assertThat(tokenService.findMemberId(second)).contains(1L);
  }

  // 2
  @Test
  void 초_미만은_잘라_센다_12시_0분_0초_700에_요청하면_0초부터_60초를_센다() throws Exception {
    // Given 김철수가 12:00:00.700에 요청함
    clock.set(Instant.parse("2026-12-03T03:00:00.700Z"));
    requestEmail("kim@a.com").andExpect(status().isOk());

    // When 12:00:59.999에 다시 요청
    clock.set(NOON_59_999);
    ResultActions early = requestEmail("kim@a.com");

    // Then 429
    제한_429(early);

    // When 12:01:00.000에 다시 요청
    clock.set(NOON_01_00);
    ResultActions onTime = requestEmail("kim@a.com");

    // Then 200
    onTime.andExpect(status().isOk());
  }

  // 3
  @Test
  void 탈퇴한_회원의_429는_김철수의_429와_응답_본문이_같고_메일은_없다() throws Exception {
    // Given 김철수와 박탈퇴가 12:00:00에 요청했고 메일 기록을 비운다
    requestEmail("kim@a.com").andExpect(status().isOk());
    requestEmail("park@a.com").andExpect(status().isOk());
    clearInvocations(mailSender);
    clock.set(NOON_30);

    // When 12:00:30에 다시 요청
    ResultActions kim = requestEmail("kim@a.com");
    ResultActions park = requestEmail("park@a.com");

    // Then
    제한_429(kim);
    제한_429(park);
    assertThat(bodyOf(park)).isEqualTo(bodyOf(kim));
    verify(mailSender, never()).send(any(MimeMessage.class));
  }

  // 4
  @Test
  void 제한은_회원별이라_다른_회원은_200이고_없는_이메일은_제한과_상관없이_404다() throws Exception {
    // Given 김철수가 방금 요청해 12:00:30에 다시 하면 429
    requestEmail("kim@a.com").andExpect(status().isOk());
    clearInvocations(mailSender);
    clock.set(NOON_30);
    제한_429(requestEmail("kim@a.com"));

    // When 이영희가 요청, no@a.com으로 두 번 요청
    ResultActions lee = requestEmail("lee@a.com");
    ResultActions no1 = requestEmail("no@a.com");
    ResultActions no2 = requestEmail("no@a.com");

    // Then
    lee.andExpect(status().isOk());
    assertThat(recipient(sentMails(1).get(0))).isEqualTo("lee@a.com");
    no1.andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error.code").value("EMAIL_NOT_REGISTERED"));
    no2.andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error.code").value("EMAIL_NOT_REGISTERED"));
  }

  // 5
  @Test
  void 요청한_적_없는_회원이_동시에_5번_요청하면_하나만_200이고_메일_한_번이다() throws Exception {
    // Given 요청한 적 없는 김철수, 시계는 멈춰 있음

    // When 스레드 5개가 동시에 요청
    List<Integer> statuses = requestConcurrently();

    // Then
    하나만_200이고_나머지는_429(statuses);
    assertThat(tokenRows()).isEqualTo(1);
    assertThat(tokenRowsOf(1)).isEqualTo(1);
    String token = tokenIn(sentMails(1).get(0));
    assertThat(tokenService.findMemberId(token)).contains(1L);
  }

  // 6
  @Test
  void 만료_60초가_지난_토큰이_있는_회원이_동시에_5번_요청하면_하나만_200이고_메일_한_번이다() throws Exception {
    // Given 12:00:00 기준 2분 전에 발급된 토큰 행이 있는 김철수
    LocalDateTime created = LocalDateTime.of(2026, 12, 3, 11, 58, 0);
    jdbc.update(
        "INSERT INTO password_reset_token (member_id, token_hash, expires_at, created_at)"
            + " VALUES (1, ?, ?, ?)",
        sha256("old-token"),
        created.plusMinutes(30),
        created);

    // When 스레드 5개가 동시에 요청
    List<Integer> statuses = requestConcurrently();

    // Then
    하나만_200이고_나머지는_429(statuses);
    assertThat(tokenRowsOf(1)).isEqualTo(1);
    String token = tokenIn(sentMails(1).get(0));
    assertThat(tokenService.findMemberId(token)).contains(1L);
    assertThat(tokenService.findMemberId("old-token")).isEmpty();
  }

  // 7
  @Test
  void 발송이_실패하면_503이고_토큰을_지워서_같은_시각에_다시_요청하면_200이다() throws Exception {
    // Given 발송기가 예외를 던짐
    doThrow(new MailSendException("smtp down")).when(mailSender).send(any(MimeMessage.class));

    // When
    ResultActions failed = requestEmail("kim@a.com");

    // Then 503이고 토큰 행이 없음
    failed
        .andExpect(status().isServiceUnavailable())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("MAIL_SEND_FAILED"));
    assertThat(tokenRows()).isZero();

    // When 발송이 고쳐진 뒤 같은 시각에 다시 요청
    doNothing().when(mailSender).send(any(MimeMessage.class));
    ResultActions retry = requestEmail("kim@a.com");

    // Then
    retry.andExpect(status().isOk());
    assertThat(tokenRowsOf(1)).isEqualTo(1);
  }

  // 8
  @Test
  void 발송하는_사이_새_토큰이_발급된_뒤_첫_발송이_실패해도_새_토큰은_남는다() throws Exception {
    // Given 첫 발송 도중 1분이 지나 같은 회원의 새 토큰이 발급되고, 그 뒤 발송이 실패함
    List<String> newTokens = new ArrayList<>();
    doAnswer(
            inv -> {
              clock.set(NOON_01_00);
              newTokens.add(tokenService.issue(1L));
              throw new MailSendException("smtp down");
            })
        .when(mailSender)
        .send(any(MimeMessage.class));

    // When 첫 요청
    ResultActions first = requestEmail("kim@a.com");

    // Then 503이고 새 토큰 행이 남아 있고 유효
    first.andExpect(status().isServiceUnavailable());
    assertThat(newTokens).hasSize(1);
    assertThat(tokenRowsOf(1)).isEqualTo(1);
    assertThat(tokenService.findMemberId(newTokens.get(0))).contains(1L);
  }
}
