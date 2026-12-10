package com.ssafy.bidalarm.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import com.ssafy.bidalarm.notification.dto.NewNotification;
import com.ssafy.bidalarm.notification.mapper.NotificationMapper;
import com.ssafy.bidalarm.notification.service.NotificationWriter;
import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** FR-FOLLOW-03.6 알림 종류 AGENCY_NEW (H2). 케이스 번호는 docs/tdd/FR-FOLLOW-03/FR-FOLLOW-03.6.md. */
@SpringBootTest
@AutoConfigureMockMvc
class AgencyNewNotificationTypeTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String BID = "R26BK01736987";

  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired JdbcTemplate jdbc;
  @Autowired AccessTokenProvider accessTokenProvider;
  @Autowired NotificationMapper notificationMapper;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (1, 10, 'owner@member.test', 'x', '홍길동', 'OWNER', 'ACTIVE')");
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM notification");
    jdbc.update("DELETE FROM notification_mute");
    jdbc.update("DELETE FROM refresh_token");
    jdbc.update("DELETE FROM member");
    jdbc.update("DELETE FROM company");
    jdbc.update("DELETE FROM bid_notice");
    jdbc.update("DELETE FROM bid");
  }

  private String bearer() {
    return "Bearer " + accessTokenProvider.issue(1, 10, "OWNER").token();
  }

  private void insertNotification(String type, String key, String createdAt) {
    jdbc.update(
        "INSERT INTO notification (member_id, type, target_key, link_id, read_at, created_at)"
            + " VALUES (1, ?, ?, ?, NULL, ?)",
        type,
        key,
        BID,
        createdAt);
  }

  private void insertMute(String type) {
    jdbc.update(
        "INSERT INTO notification_mute (member_id, type, created_at)"
            + " VALUES (1, ?, '2026-12-10 09:00:00')",
        type);
  }

  // 2
  @Test
  void AGENCY_NEW는_알림과_끈_종류_테이블에_들어가고_모르는_종류는_CHECK_예외다() {
    // Given
    String type = NotificationType.valueOf("AGENCY_NEW").name();

    // When / Then
    insertNotification(type, "k1", "2026-12-10 09:00:00");
    insertMute(type);
    assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM notification", Integer.class))
        .isEqualTo(1);
    assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM notification_mute", Integer.class))
        .isEqualTo(1);
    assertThatThrownBy(() -> insertNotification("FOO", "k2", "2026-12-10 09:00:00"))
        .isInstanceOf(DataIntegrityViolationException.class);
    assertThatThrownBy(() -> insertMute("FOO")).isInstanceOf(DataIntegrityViolationException.class);
  }

  // 4
  @Test
  void AGENCY_NEW를_끄면_200이고_설정_보기에서_그_줄만_false다() throws Exception {
    // Given 모두 켜진 회원 1
    // When
    mockMvc
        .perform(
            put(URI.create("/api/notifications/settings/AGENCY_NEW"))
                .header("Authorization", bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"enabled\":false}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.type").value("AGENCY_NEW"))
        .andExpect(jsonPath("$.data.enabled").value(false));

    // Then
    String body =
        mockMvc
            .perform(get("/api/notifications/settings").header("Authorization", bearer()))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();
    List<String> off = new ArrayList<>();
    objectMapper
        .readTree(body)
        .path("data")
        .path("items")
        .forEach(
            i -> {
              if (!i.path("enabled").asBoolean()) {
                off.add(i.path("type").asText());
              }
            });
    assertThat(off).containsExactly("AGENCY_NEW");
  }

  // 5
  @Test
  void AGENCY_NEW를_끈_회원에게는_AGENCY_NEW_알림이_저장되지_않는다() {
    // Given
    String type = NotificationType.valueOf("AGENCY_NEW").name();
    insertMute(type);
    NotificationWriter writer =
        new NotificationWriter(
            notificationMapper, Clock.fixed(Instant.parse("2026-12-10T01:00:00Z"), KST));

    // When
    int saved = writer.saveAll(List.of(new NewNotification(1, type, BID, BID)));

    // Then
    assertThat(saved).isZero();
    assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM notification", Integer.class)).isZero();
  }

  // 6
  @Test
  void group이_BID이면_AGENCY_NEW만_나오고_title은_최신_차수_공고명이다() throws Exception {
    // Given AGENCY_NEW(공고번호 링크) + COMMENT_NEW, 공고 차수 000·001
    jdbc.update("INSERT INTO bid (bid_no) VALUES (?)", BID);
    jdbc.update(
        "INSERT INTO bid_notice (bid_no, bid_ord, title, raw_json, collected_at)"
            + " VALUES (?, '000', '옛 공고명', '{}', '2026-12-07 09:00:00')",
        BID);
    jdbc.update(
        "INSERT INTO bid_notice (bid_no, bid_ord, title, raw_json, collected_at)"
            + " VALUES (?, '001', '최신 공고명', '{}', '2026-12-08 09:00:00')",
        BID);
    insertNotification("AGENCY_NEW", "k1", "2026-12-09 09:00:00");
    insertNotification("COMMENT_NEW", "k2", "2026-12-09 10:00:00");

    // When
    String body =
        mockMvc
            .perform(get("/api/notifications?group=BID").header("Authorization", bearer()))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();

    // Then
    JsonNode items = objectMapper.readTree(body).path("data").path("items");
    assertThat(items).hasSize(1);
    assertThat(items.get(0).path("type").asText()).isEqualTo("AGENCY_NEW");
    assertThat(items.get(0).path("title").asText()).isEqualTo("최신 공고명");
  }
}
