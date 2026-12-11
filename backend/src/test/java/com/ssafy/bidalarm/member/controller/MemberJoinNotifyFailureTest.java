package com.ssafy.bidalarm.member.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.notification.service.NotificationWriter;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** FR-USER-07.21 케이스 7: 알림 저장이 예외를 던져도 가입은 성공하고 경고 로그 한 번. */
@SpringBootTest
@AutoConfigureMockMvc
class MemberJoinNotifyFailureTest {

  @MockitoBean NotificationWriter writer;

  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired JdbcTemplate jdbc;

  private ListAppender<ILoggingEvent> appender;
  private Logger rootLogger;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name, invite_code) VALUES (10, '가나다건설', 'ABCD2345')");
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (10, 10, 'owner@x.com', 'hash', '대표', 'OWNER', 'ACTIVE')");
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

  // 7
  @Test
  void 알림_저장이_예외를_던져도_가입은_201이고_회원이_있고_경고_로그는_한_번이다() throws Exception {
    // Given
    when(writer.saveAll(anyList())).thenThrow(new IllegalStateException("저장 실패"));
    Map<String, Object> body = new HashMap<>();
    body.put("email", "new@b.com");
    body.put("password", "abcd1234");
    body.put("name", "홍길동");
    body.put("memberType", "COMPANY");
    body.put("inviteCode", "ABCD2345");

    // When
    ResultActions result =
        mockMvc.perform(
            post("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)));

    // Then
    result.andExpect(status().isCreated());
    Integer members =
        jdbc.queryForObject("SELECT COUNT(*) FROM member WHERE email = 'new@b.com'", Integer.class);
    assertThat(members).isEqualTo(1);
    long warns =
        appender.list.stream().filter(e -> e.getLevel().isGreaterOrEqual(Level.WARN)).count();
    assertThat(warns).isEqualTo(1);
  }
}
