package com.ssafy.bidalarm.member.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.member.service.PasswordResetTokenService;
import jakarta.mail.Message;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
 * FR-USER-10.6 비밀번호 없는 회원의 비밀번호 찾기(안내 메일). 08.3과 같은 환경(H2 + 가짜 JavaMailSender + 바꿀 수 있는 KST 시계, 시작
 * 2026-12-03 12:00:00). 구글가입(1, password_hash NULL) ACTIVE, 탈퇴구글(2, NULL) INACTIVE, 연결회원(3, 비밀번호
 * 있음+구글 연결) ACTIVE.
 */
@SpringBootTest(
    properties = {"spring.mail.username=noreply@a.com", "spring.mail.password=fake-app-password"})
@AutoConfigureMockMvc
class PasswordlessResetTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final Instant NOON = Instant.parse("2026-12-03T03:00:00Z");
  private static final Instant NOON_59 = Instant.parse("2026-12-03T03:00:59Z");
  private static final Instant NOON_01_00 = Instant.parse("2026-12-03T03:01:00Z");
  private static final String URL = "/api/auth/password-reset/request";
  private static final String CONFIRM = "/api/auth/password-reset/confirm";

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
    insertMember(1, "kim@a.com", "김구글", null, "ACTIVE");
    insertMember(2, "park@a.com", "박탈퇴", null, "INACTIVE");
    insertMember(3, "lee@a.com", "이연결", "existing-hash", "ACTIVE");
    jdbc.update(
        "INSERT INTO member_oauth (member_id, provider, provider_user_id, created_at)"
            + " VALUES (3, 'GOOGLE', 'sub-lee', ?)",
        java.time.LocalDateTime.of(2026, 12, 3, 11, 0, 0));
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM password_reset_token");
    jdbc.update("DELETE FROM refresh_token");
    jdbc.update("DELETE FROM member_oauth");
    jdbc.update("DELETE FROM member");
    jdbc.update("DELETE FROM company");
  }

  private void insertMember(long id, String email, String name, String hash, String status) {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (?, 10, ?, ?, ?, 'OWNER', ?)",
        id,
        email,
        hash,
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

  private int tokenRows() {
    return jdbc.queryForObject("SELECT COUNT(*) FROM password_reset_token", Integer.class);
  }

  private List<MimeMessage> sentMails(int times) {
    ArgumentCaptor<MimeMessage> captor = ArgumentCaptor.forClass(MimeMessage.class);
    verify(mailSender, times(times)).send(captor.capture());
    return captor.getAllValues();
  }

  private static String recipient(MimeMessage mail) throws Exception {
    assertThat(mail.getRecipients(Message.RecipientType.TO)).hasSize(1);
    return ((InternetAddress) mail.getRecipients(Message.RecipientType.TO)[0]).getAddress();
  }

  // 1
  @Test
  void 비밀번호_없는_회원이_요청하면_200이고_구글_안내_메일_한_통과_토큰_한_행이_생긴다() throws Exception {
    // Given 비밀번호 없는 ACTIVE 회원 kim@a.com

    // When
    ResultActions result = requestEmail("kim@a.com");

    // Then
    String body =
        result
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.success").value(true))
            .andReturn()
            .getResponse()
            .getContentAsString();
    JsonNode json = objectMapper.readTree(body);
    assertThat(json.get("data") == null || json.get("data").isNull()).isTrue();
    MimeMessage mail = sentMails(1).get(0);
    assertThat(recipient(mail)).isEqualTo("kim@a.com");
    InternetAddress from = (InternetAddress) mail.getFrom()[0];
    assertThat(from.getPersonal()).isEqualTo("입찰떡");
    assertThat(from.getAddress()).isEqualTo("noreply@a.com");
    assertThat(mail.getSubject()).isEqualTo("[입찰떡] 구글로 가입한 계정이에요");
    String text = (String) mail.getContent();
    assertThat(text)
        .contains("비밀번호 없이 구글로 로그인하는 계정이에요. 로그인 화면에서 구글로 로그인해 주세요")
        .contains("http://localhost:5173/login")
        .contains("요청하지 않았다면 이 메일을 무시해 주세요")
        .doesNotContain("reset-password")
        .doesNotContain("token");
    assertThat(tokenRows()).isEqualTo(1);
  }

  // 2
  @Test
  void 안내_메일도_60초_제한이_걸려_59초는_429이고_60초는_200이다() throws Exception {
    // Given 12:00:00에 요청함
    requestEmail("kim@a.com").andExpect(status().isOk());

    // When 12:00:59에 다시 요청
    clock.set(NOON_59);
    ResultActions early = requestEmail("kim@a.com");

    // Then 429
    early
        .andExpect(status().isTooManyRequests())
        .andExpect(jsonPath("$.error.code").value("TOO_MANY_REQUESTS"));

    // When 12:01:00에 다시 요청
    clock.set(NOON_01_00);
    ResultActions onTime = requestEmail("kim@a.com");

    // Then 200이고 안내 메일 2통째
    onTime.andExpect(status().isOk());
    List<MimeMessage> mails = sentMails(2);
    assertThat(mails.get(1).getSubject()).isEqualTo("[입찰떡] 구글로 가입한 계정이에요");
  }

  // 3
  @Test
  void 안내_메일_발송이_실패하면_503이고_토큰_행이_없다() throws Exception {
    // Given 발송기가 예외를 던짐
    doThrow(new MailSendException("smtp down")).when(mailSender).send(any(MimeMessage.class));

    // When
    ResultActions result = requestEmail("kim@a.com");

    // Then
    result
        .andExpect(status().isServiceUnavailable())
        .andExpect(jsonPath("$.error.code").value("MAIL_SEND_FAILED"));
    assertThat(tokenRows()).isZero();
    assertThat(sentMails(1).get(0).getSubject()).isEqualTo("[입찰떡] 구글로 가입한 계정이에요");
  }

  // 4
  @Test
  void 비밀번호_없는_회원의_토큰으로_confirm하면_400이고_비밀번호는_NULL_그대로다() throws Exception {
    // Given 비밀번호 없는 회원 1의 토큰
    String token = tokenService.issue(1L);

    // When 규칙에 맞는 새 비밀번호로 confirm
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("token", token);
    body.put("newPassword", "newPass1234");
    ResultActions result =
        mockMvc.perform(
            post(CONFIRM)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)));

    // Then
    result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_RESET_TOKEN"));
    String hash =
        jdbc.queryForObject("SELECT password_hash FROM member WHERE id = 1", String.class);
    assertThat(hash).isNull();
  }

  // 5
  @Test
  void 비밀번호_있고_구글을_이은_회원은_재설정_링크_메일을_받는다() throws Exception {
    // Given 이연결(비밀번호 있음, 구글 연결)

    // When
    ResultActions result = requestEmail("lee@a.com");

    // Then
    result.andExpect(status().isOk());
    MimeMessage mail = sentMails(1).get(0);
    assertThat(mail.getSubject()).isEqualTo("[입찰떡] 비밀번호 재설정 안내");
    assertThat((String) mail.getContent()).contains("reset-password?token=");
  }

  // 6
  @Test
  void 비밀번호_없는_탈퇴_회원은_200이고_메일이_없다() throws Exception {
    // Given 박탈퇴(INACTIVE, 비밀번호 없음)

    // When
    ResultActions result = requestEmail("park@a.com");

    // Then
    result.andExpect(status().isOk());
    verify(mailSender, never()).send(any(MimeMessage.class));
  }

  // 7
  @Test
  void 가입되지_않은_이메일은_404_그대로다() throws Exception {
    // Given 가입되지 않은 no@a.com

    // When
    ResultActions result = requestEmail("no@a.com");

    // Then
    result
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error.code").value("EMAIL_NOT_REGISTERED"));
    verify(mailSender, never()).send(any(MimeMessage.class));
  }
}
