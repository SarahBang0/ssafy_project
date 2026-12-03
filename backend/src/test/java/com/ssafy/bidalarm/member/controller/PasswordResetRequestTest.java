package com.ssafy.bidalarm.member.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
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
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * FR-USER-08.3 재설정 요청 API. H2 + 가짜 JavaMailSender + 바꿀 수 있는 KST 시계(2026-12-03 12:00:00). 08.4(60초
 * 제한·발송 실패 때 토큰 지우기)는 다루지 않는다.
 */
@SpringBootTest(
    properties = {"spring.mail.username=noreply@a.com", "spring.mail.password=fake-app-password"})
@AutoConfigureMockMvc
class PasswordResetRequestTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final Instant NOON = Instant.parse("2026-12-03T03:00:00Z");
  private static final String URL = "/api/auth/password-reset/request";
  private static final String EMAIL_MESSAGE = "이메일 형식이 올바르지 않아요";
  private static final Pattern LINK_TOKEN =
      Pattern.compile("reset-password\\?token=([A-Za-z0-9_-]+)");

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

  private ResultActions requestWithBody(String json) throws Exception {
    return mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(json));
  }

  private ResultActions requestEmail(String email) throws Exception {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("email", email);
    return requestWithBody(objectMapper.writeValueAsString(body));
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

  private void 응답은_400_이메일형식(ResultActions r) throws Exception {
    r.andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"))
        .andExpect(jsonPath("$.error.message").value(EMAIL_MESSAGE));
  }

  // 1
  @Test
  void 가입한_이메일로_요청하면_200이고_토큰_한_행과_메일_한_번이_생긴다() throws Exception {
    // Given 로그인하지 않음, 김철수 ACTIVE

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
    result.andExpect(header().doesNotExist("Set-Cookie"));
    assertThat(tokenRows()).isEqualTo(1);
    assertThat(tokenRowsOf(1)).isEqualTo(1);
    MimeMessage mail = sentMails(1).get(0);
    assertThat(recipient(mail)).isEqualTo("kim@a.com");
    String token = tokenIn(mail);
    assertThat(tokenService.findMemberId(token)).contains(1L);
    assertThat(body).doesNotContain(token);
  }

  // 2
  @Test
  void 앞뒤_공백과_대문자가_섞인_이메일도_같은_회원으로_본다() throws Exception {
    // Given 김철수 kim@a.com

    // When
    ResultActions result = requestEmail(" KIM@A.com ");

    // Then
    result.andExpect(status().isOk());
    assertThat(tokenRows()).isEqualTo(1);
    assertThat(tokenRowsOf(1)).isEqualTo(1);
    assertThat(recipient(sentMails(1).get(0))).isEqualTo("kim@a.com");
  }

  // 3
  @Test
  void 가입되지_않은_이메일이면_404이고_토큰도_메일도_없다() throws Exception {
    // Given 가입되지 않은 no@a.com

    // When
    ResultActions result = requestEmail("no@a.com");

    // Then
    result
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("EMAIL_NOT_REGISTERED"))
        .andExpect(jsonPath("$.error.message").value("가입되지 않은 이메일이에요"));
    assertThat(tokenRows()).isZero();
    verify(mailSender, never()).send(any(MimeMessage.class));
  }

  // 4
  @Test
  void 탈퇴한_회원이어도_같은_응답을_주고_토큰만_만들며_메일은_보내지_않는다() throws Exception {
    // Given 김철수 요청의 응답을 기준으로 삼고 메일 기록을 비운다
    String activeBody = requestEmail("kim@a.com").andReturn().getResponse().getContentAsString();
    clearInvocations(mailSender);

    // When
    ResultActions result = requestEmail("park@a.com");

    // Then
    String body = result.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    assertThat(body).isEqualTo(activeBody);
    assertThat(tokenRowsOf(2)).isEqualTo(1);
    verify(mailSender, never()).send(any(MimeMessage.class));
  }

  static List<String> 잘못된_이메일() {
    String longEmail = "a".repeat(60) + "@" + "b".repeat(36) + ".com";
    assertThat(longEmail).hasSize(101);
    return java.util.Arrays.asList(null, "", "   ", "not-an-email", longEmail);
  }

  // 5
  @ParameterizedTest
  @MethodSource("잘못된_이메일")
  void 이메일이_비었거나_형식이_틀리거나_101자면_400이고_토큰도_메일도_없다(String email) throws Exception {
    // Given 비었거나 틀린 이메일

    // When
    ResultActions result = requestEmail(email);

    // Then
    응답은_400_이메일형식(result);
    assertThat(tokenRows()).isZero();
    verify(mailSender, never()).send(any(MimeMessage.class));
  }

  static List<String> 잘못된_본문() {
    return List.of("", "{\"email\": ");
  }

  // 6
  @ParameterizedTest
  @MethodSource("잘못된_본문")
  void 본문이_없거나_JSON이_깨졌으면_400이고_토큰도_메일도_없다(String json) throws Exception {
    // Given 본문 없음 또는 깨진 JSON

    // When
    ResultActions result = requestWithBody(json);

    // Then
    result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
    assertThat(tokenRows()).isZero();
    verify(mailSender, never()).send(any(MimeMessage.class));
  }

  // 7
  @Test
  void 같은_회원이_1분_뒤_다시_요청하면_새_토큰만_유효하다() throws Exception {
    // Given 김철수가 12:00:00에 요청함
    requestEmail("kim@a.com").andExpect(status().isOk());
    clock.set(Instant.parse("2026-12-03T03:01:00Z"));

    // When 12:01:00에 다시 요청
    ResultActions result = requestEmail("kim@a.com");

    // Then
    result.andExpect(status().isOk());
    assertThat(tokenRowsOf(1)).isEqualTo(1);
    List<MimeMessage> mails = sentMails(2);
    String first = tokenIn(mails.get(0));
    String second = tokenIn(mails.get(1));
    assertThat(tokenService.findMemberId(first)).isEmpty();
    assertThat(tokenService.findMemberId(second)).contains(1L);
  }
}
