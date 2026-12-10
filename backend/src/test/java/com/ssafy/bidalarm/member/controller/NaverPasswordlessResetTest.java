package com.ssafy.bidalarm.member.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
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
import org.springframework.beans.factory.annotation.Value;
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
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

/**
 * FR-USER-10.15 비밀번호 없는 네이버 회원의 비밀번호 찾기(안내 메일). H2 + 가짜 JavaMailSender + 바꿀 수 있는 KST 시계(시작
 * 2026-12-03 12:00:00). 1: 네이버만(비밀번호 없음), 2: 구글만(없음), 3: 아무것도 안 이어짐(없음), 4: 네이버+비밀번호 있음.
 */
@SpringBootTest(
    properties = {"spring.mail.username=noreply@a.com", "spring.mail.password=fake-app-password"})
@AutoConfigureMockMvc
class NaverPasswordlessResetTest {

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

  @Value("${app.name}")
  String appName;

  @Value("${app.base-url}")
  String appBaseUrl;

  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired JdbcTemplate jdbc;
  @Autowired MutableClock clock;
  @Autowired PasswordResetTokenService tokenService;
  @Autowired AccessTokenProvider accessTokenProvider;

  @BeforeEach
  void setUp() {
    clean();
    clock.set(NOON);
    when(mailSender.createMimeMessage())
        .thenAnswer(inv -> new JavaMailSenderImpl().createMimeMessage());
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    insertMember(1, "nav@a.com", null);
    insertMember(2, "goo@a.com", null);
    insertMember(3, "none@a.com", null);
    insertMember(4, "both@a.com", "existing-hash");
    insertOauth(1, "NAVER", "naver-1");
    insertOauth(2, "GOOGLE", "sub-2");
    insertOauth(4, "NAVER", "naver-4");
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

  private void insertMember(long id, String email, String hash) {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (?, 10, ?, ?, '홍길동', 'OWNER', 'ACTIVE')",
        id,
        email,
        hash);
  }

  private void insertOauth(long memberId, String provider, String sub) {
    jdbc.update(
        "INSERT INTO member_oauth (member_id, provider, provider_user_id) VALUES (?, ?, ?)",
        memberId,
        provider,
        sub);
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

  private String naverSubject() {
    return "[" + appName + "] 네이버로 가입한 계정이에요";
  }

  // 1
  @Test
  void 네이버만_이은_비밀번호_없는_회원이_요청하면_네이버_안내_메일_한_통이_간다() throws Exception {
    // Given 네이버만 이어진 비밀번호 없는 회원 nav@a.com

    // When
    ResultActions result = requestEmail("nav@a.com");

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true));
    MimeMessage mail = sentMails(1).get(0);
    assertThat(((InternetAddress) mail.getRecipients(Message.RecipientType.TO)[0]).getAddress())
        .isEqualTo("nav@a.com");
    assertThat(mail.getSubject()).isEqualTo(naverSubject());
    String base =
        appBaseUrl.endsWith("/") ? appBaseUrl.substring(0, appBaseUrl.length() - 1) : appBaseUrl;
    assertThat((String) mail.getContent())
        .contains("비밀번호 없이 네이버로 로그인하는 계정이에요. 로그인 화면에서 네이버로 로그인해 주세요")
        .contains(base + "/login")
        .contains("요청하지 않았다면 이 메일을 무시해 주세요")
        .doesNotContain("reset-password")
        .doesNotContain("token");
  }

  // 2
  @Test
  void 네이버_안내_메일도_60초_제한이_걸려_59초는_429이고_60초는_200이다() throws Exception {
    // Given 12:00:00에 요청함
    requestEmail("nav@a.com").andExpect(status().isOk());

    // When 12:00:59
    clock.set(NOON_59);
    ResultActions early = requestEmail("nav@a.com");

    // Then
    early.andExpect(status().isTooManyRequests());

    // When 12:01:00
    clock.set(NOON_01_00);
    ResultActions onTime = requestEmail("nav@a.com");

    // Then 200이고 네이버 안내 메일 2통째
    onTime.andExpect(status().isOk());
    assertThat(sentMails(2).get(1).getSubject()).isEqualTo(naverSubject());
  }

  // 3
  @Test
  void 네이버_안내_메일_발송이_실패하면_503이고_토큰_행이_없다() throws Exception {
    // Given 발송기가 예외를 던짐
    doThrow(new MailSendException("smtp down")).when(mailSender).send(any(MimeMessage.class));

    // When
    ResultActions result = requestEmail("nav@a.com");

    // Then
    result
        .andExpect(status().isServiceUnavailable())
        .andExpect(jsonPath("$.error.code").value("MAIL_SEND_FAILED"));
    assertThat(tokenRows()).isZero();
    assertThat(sentMails(1).get(0).getSubject()).isEqualTo(naverSubject());
  }

  // 4
  @Test
  void 네이버_회원의_토큰으로_confirm하면_400이고_비밀번호는_NULL_그대로다() throws Exception {
    // Given 네이버 회원 1의 토큰
    String token = tokenService.issue(1L);
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("token", token);
    body.put("newPassword", "newPass1234");

    // When
    ResultActions result =
        mockMvc.perform(
            post(CONFIRM)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)));

    // Then
    result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_RESET_TOKEN"));
    assertThat(jdbc.queryForObject("SELECT password_hash FROM member WHERE id = 1", String.class))
        .isNull();
  }

  // 5-a
  @Test
  void 구글만_이은_비밀번호_없는_회원은_구글_안내_메일을_받는다() throws Exception {
    // Given 구글만 이어진 비밀번호 없는 회원 goo@a.com

    // When
    ResultActions result = requestEmail("goo@a.com");

    // Then
    result.andExpect(status().isOk());
    MimeMessage mail = sentMails(1).get(0);
    assertThat(mail.getSubject()).isEqualTo("[" + appName + "] 구글로 가입한 계정이에요");
    assertThat((String) mail.getContent()).contains("구글로 로그인");
  }

  // 5-b
  @Test
  void 아무것도_안_이은_비밀번호_없는_회원은_구글_안내_메일을_받는다() throws Exception {
    // Given 연결이 없는 비밀번호 없는 회원 none@a.com

    // When
    ResultActions result = requestEmail("none@a.com");

    // Then
    result.andExpect(status().isOk());
    assertThat(sentMails(1).get(0).getSubject()).isEqualTo("[" + appName + "] 구글로 가입한 계정이에요");
  }

  // 6-a
  @Test
  void 네이버_회원이_이메일을_보내면_탈퇴된다() throws Exception {
    // Given 네이버만 이어진 비밀번호 없는 회원 1

    // When
    MvcResult result =
        mockMvc
            .perform(
                delete("/api/members/me")
                    .header("Authorization", "Bearer " + access(1))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"email\":\"nav@a.com\"}"))
            .andReturn();

    // Then
    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    assertThat(jdbc.queryForObject("SELECT status FROM member WHERE id = 1", String.class))
        .isEqualTo("INACTIVE");
  }

  // 6-b
  @Test
  void 네이버_회원이_비밀번호로_로그인하면_401이다() throws Exception {
    // Given 네이버만 이어진 비밀번호 없는 회원 1

    // When
    MvcResult result =
        mockMvc
            .perform(
                post("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"email\":\"nav@a.com\",\"password\":\"abcd1234\"}"))
            .andReturn();

    // Then
    assertThat(result.getResponse().getStatus()).isEqualTo(401);
  }

  // 6-c
  @Test
  void 네이버_회원이_비밀번호를_바꾸면_400이고_NULL_그대로다() throws Exception {
    // Given 네이버만 이어진 비밀번호 없는 회원 1

    // When
    MvcResult result =
        mockMvc
            .perform(
                patch("/api/members/me/password")
                    .header("Authorization", "Bearer " + access(1))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"currentPassword\":\"abcd1234\",\"newPassword\":\"newpass99\"}"))
            .andReturn();

    // Then
    assertThat(result.getResponse().getStatus()).isEqualTo(400);
    assertThat(jdbc.queryForObject("SELECT password_hash FROM member WHERE id = 1", String.class))
        .isNull();
  }

  // 6-d
  @Test
  void 네이버_회원의_내_정보_hasPassword는_false다() throws Exception {
    // Given 네이버만 이어진 비밀번호 없는 회원 1

    // When
    String json =
        mockMvc
            .perform(get("/api/members/me").header("Authorization", "Bearer " + access(1)))
            .andReturn()
            .getResponse()
            .getContentAsString();

    // Then
    assertThat(objectMapper.readTree(json).path("data").path("hasPassword").asBoolean(true))
        .isFalse();
  }

  private String access(long memberId) {
    return accessTokenProvider.issue(memberId, 10, "OWNER").token();
  }
}
