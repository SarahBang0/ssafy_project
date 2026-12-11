package com.ssafy.bidalarm.member.controller;

import static com.ssafy.bidalarm.member.controller.GoogleSignupFixtures.EMAIL;
import static com.ssafy.bidalarm.member.controller.GoogleSignupFixtures.T1200;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.auth.GoogleTicketProvider;
import com.ssafy.bidalarm.global.auth.NaverTicketProvider;
import com.ssafy.bidalarm.member.client.GoogleClient;
import com.ssafy.bidalarm.member.client.NaverClient;
import com.ssafy.bidalarm.member.controller.GoogleSignupFixtures.MutableClock;
import com.ssafy.bidalarm.notification.service.MemberJoinNotifier;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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

/** FR-USER-07.21 초대 코드로 합류하면 대표에게 MEMBER_JOINED 알림 (케이스 1~6, 8~10). */
@SpringBootTest
@AutoConfigureMockMvc
class MemberJoinNotifyTest {

  private static final long COMPANY_ID = 10L;
  private static final long OWNER_ID = 10L;
  private static final String CODE = "ABCD2345";

  @TestConfiguration
  static class TestBeans {
    @Bean
    @Primary
    MutableClock mutableClock() {
      return new MutableClock();
    }
  }

  @MockitoBean GoogleClient googleClient;
  @MockitoBean NaverClient naverClient;

  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired JdbcTemplate jdbc;
  @Autowired MutableClock clock;
  @Autowired GoogleTicketProvider googleTickets;
  @Autowired NaverTicketProvider naverTickets;
  @Autowired MemberJoinNotifier notifier;

  private ListAppender<ILoggingEvent> appender;
  private Logger rootLogger;

  @BeforeEach
  void setUp() {
    clean();
    clock.set(T1200);
    insertCompanyWithOwner("ACTIVE");
    rootLogger = (Logger) LoggerFactory.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME);
    appender = new ListAppender<>();
    appender.start();
    rootLogger.addAppender(appender);
  }

  @AfterEach
  void tearDown() {
    rootLogger.detachAppender(appender);
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM notification");
    jdbc.update("DELETE FROM notification_mute");
    GoogleSignupFixtures.clean(jdbc);
  }

  private void insertCompanyWithOwner(String ownerStatus) {
    jdbc.update(
        "INSERT INTO company (id, name, invite_code) VALUES (?, '가나다건설', ?)", COMPANY_ID, CODE);
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (?, ?, 'owner@x.com', 'hash', '대표', 'OWNER', ?)",
        OWNER_ID,
        COMPANY_ID,
        ownerStatus);
  }

  private ResultActions emailSignup(String companyName, String memberType, String inviteCode)
      throws Exception {
    Map<String, Object> body = new HashMap<>();
    body.put("email", "new@b.com");
    body.put("password", "abcd1234");
    body.put("name", "홍길동");
    if (companyName != null) {
      body.put("companyName", companyName);
    }
    if (memberType != null) {
      body.put("memberType", memberType);
    }
    if (inviteCode != null) {
      body.put("inviteCode", inviteCode);
    }
    return mockMvc.perform(
        post("/api/auth/signup")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(body)));
  }

  private ResultActions oauthSignup(
      String path, String ticket, String memberType, String inviteCode) throws Exception {
    Map<String, Object> body = new HashMap<>();
    body.put("ticket", ticket);
    body.put("name", "홍길동");
    body.put("memberType", memberType);
    body.put("inviteCode", inviteCode);
    return mockMvc.perform(
        post(path)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(body)));
  }

  private List<Map<String, Object>> joinedRows() {
    return jdbc.queryForList(
        "SELECT member_id, type, target_key, link_id FROM notification"
            + " WHERE type = 'MEMBER_JOINED'");
  }

  private long newMemberId(String email) {
    return jdbc.queryForObject("SELECT id FROM member WHERE email = ?", Long.class, email);
  }

  private void assertOneJoinedRowFor(long newMemberId) {
    List<Map<String, Object>> rows = joinedRows();
    assertThat(rows).hasSize(1);
    Map<String, Object> row = rows.get(0);
    assertThat(((Number) row.get("member_id")).longValue()).isEqualTo(OWNER_ID);
    assertThat(row.get("target_key")).isEqualTo(String.valueOf(newMemberId));
    assertThat(row.get("link_id")).isEqualTo(String.valueOf(newMemberId));
  }

  private long warnCount() {
    return appender.list.stream().filter(e -> e.getLevel().isGreaterOrEqual(Level.WARN)).count();
  }

  // 1
  @Test
  void 이메일로_초대_코드_가입하면_대표에게_MEMBER_JOINED가_하나_생긴다() throws Exception {
    // When
    ResultActions result = emailSignup(null, "COMPANY", CODE);

    // Then
    result.andExpect(status().isCreated());
    assertOneJoinedRowFor(newMemberId("new@b.com"));
  }

  // 2
  @Test
  void 구글로_초대_코드_가입하면_대표에게_MEMBER_JOINED가_하나_생긴다() throws Exception {
    // Given
    String ticket = googleTickets.issue(GoogleTicketProvider.Purpose.SIGNUP, "sub-new-1", EMAIL);

    // When
    ResultActions result = oauthSignup("/api/auth/google/signup", ticket, "COMPANY", CODE);

    // Then
    result.andExpect(status().isCreated());
    assertOneJoinedRowFor(newMemberId(EMAIL));
  }

  // 3
  @Test
  void 네이버로_초대_코드_가입하면_대표에게_MEMBER_JOINED가_하나_생긴다() throws Exception {
    // Given
    String ticket = naverTickets.issue(NaverTicketProvider.Purpose.SIGNUP, "naver-join-1", EMAIL);

    // When
    ResultActions result = oauthSignup("/api/auth/naver/signup", ticket, "COMPANY", CODE);

    // Then
    result.andExpect(status().isCreated());
    assertOneJoinedRowFor(newMemberId(EMAIL));
  }

  // 1 (리뷰 참고: 같은 회사 조건)
  @Test
  void 초대_코드로_가입해도_다른_회사의_대표에게는_MEMBER_JOINED가_없다() throws Exception {
    // Given 다른 회사 11의 ACTIVE 대표 11
    jdbc.update("INSERT INTO company (id, name, invite_code) VALUES (11, '다른건설', 'EFGH2345')");
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (11, 11, 'other-owner@x.com', 'hash', '타사대표', 'OWNER', 'ACTIVE')");

    // When
    ResultActions result = emailSignup(null, "COMPANY", CODE);

    // Then 우리 회사 대표 한 사람에게만
    result.andExpect(status().isCreated());
    assertOneJoinedRowFor(newMemberId("new@b.com"));
  }

  // 4
  @Test
  void 새_회사를_만들며_가입하면_MEMBER_JOINED가_없다() throws Exception {
    // When
    ResultActions result = emailSignup("새건설", null, null);

    // Then
    result.andExpect(status().isCreated());
    assertThat(joinedRows()).isEmpty();
  }

  // 5
  @Test
  void 개인으로_가입하면_MEMBER_JOINED가_없다() throws Exception {
    // When
    ResultActions result = emailSignup(null, "PERSONAL", null);

    // Then
    result.andExpect(status().isCreated());
    assertThat(joinedRows()).isEmpty();
  }

  // 6
  @Test
  void 대표가_MEMBER_JOINED를_껐으면_가입은_되고_알림은_없다() throws Exception {
    // Given
    jdbc.update(
        "INSERT INTO notification_mute (member_id, type, created_at)"
            + " VALUES (?, 'MEMBER_JOINED', '2026-12-03 12:00:00')",
        OWNER_ID);

    // When
    ResultActions result = emailSignup(null, "COMPANY", CODE);

    // Then
    result.andExpect(status().isCreated());
    assertThat(joinedRows()).isEmpty();
  }

  // 8
  @Test
  void 같은_대표와_새_회원으로_알림을_두_번_만들어도_한_행이고_예외가_없다() {
    // Given
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (20, ?, 'joined@x.com', 'hash', '신입', 'MEMBER', 'ACTIVE')",
        COMPANY_ID);

    // When
    notifier.notifyJoined(COMPANY_ID, 20L);
    notifier.notifyJoined(COMPANY_ID, 20L);

    // Then
    assertOneJoinedRowFor(20L);
  }

  // 9
  @Test
  void 없는_초대_코드면_400_INVITE_CODE_INVALID이고_MEMBER_JOINED가_없다() throws Exception {
    // When
    ResultActions result = emailSignup(null, "COMPANY", "ZZZZZZZZ");

    // Then
    result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVITE_CODE_INVALID"));
    assertThat(joinedRows()).isEmpty();
  }

  // 9
  @Test
  void 이미_있는_이메일이면_맞는_코드여도_409이고_MEMBER_JOINED가_없다() throws Exception {
    // Given
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (30, ?, 'new@b.com', 'hash', '기존', 'MEMBER', 'ACTIVE')",
        COMPANY_ID);

    // When
    ResultActions result = emailSignup(null, "COMPANY", CODE);

    // Then
    result
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error.code").value("EMAIL_ALREADY_EXISTS"));
    assertThat(joinedRows()).isEmpty();
  }

  // 10 (가입 경로는 INACTIVE 대표의 코드를 400으로 막으므로, 알림 만들기 단계에서 직접 확인한다)
  @Test
  void 대표가_INACTIVE이면_알림도_경고_로그도_없다() {
    // Given
    jdbc.update("UPDATE member SET status = 'INACTIVE' WHERE id = ?", OWNER_ID);
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (20, ?, 'joined@x.com', 'hash', '신입', 'MEMBER', 'ACTIVE')",
        COMPANY_ID);

    // When
    notifier.notifyJoined(COMPANY_ID, 20L);

    // Then
    assertThat(joinedRows()).isEmpty();
    assertThat(warnCount()).isZero();
  }
}
