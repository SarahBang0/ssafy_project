package com.ssafy.bidalarm.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** FR-USER-07.20 알림 종류 MEMBER_JOINED (H2). 케이스 번호는 docs/tdd/FR-USER-07/FR-USER-07.20.md. */
@SpringBootTest
@AutoConfigureMockMvc
class MemberJoinedNotificationTypeTest {

  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired JdbcTemplate jdbc;
  @Autowired AccessTokenProvider accessTokenProvider;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    insertMember(1, "홍길동", "ACTIVE");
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

  private void insertMember(long id, String name, String status) {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (?, 10, ?, 'x', ?, 'MEMBER', ?)",
        id,
        "m" + id + "@member.test",
        name,
        status);
  }

  private String bearer() {
    return "Bearer " + accessTokenProvider.issue(1, 10, "OWNER").token();
  }

  private void insertNotification(String type, String key, String linkId, String createdAt) {
    jdbc.update(
        "INSERT INTO notification (member_id, type, target_key, link_id, read_at, created_at)"
            + " VALUES (1, ?, ?, ?, NULL, ?)",
        type,
        key,
        linkId,
        createdAt);
  }

  private void insertMute(String type) {
    jdbc.update(
        "INSERT INTO notification_mute (member_id, type, created_at)"
            + " VALUES (1, ?, '2026-12-10 09:00:00')",
        type);
  }

  private JsonNode list(String query) throws Exception {
    String body =
        mockMvc
            .perform(get("/api/notifications" + query).header("Authorization", bearer()))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();
    return objectMapper.readTree(body).path("data").path("items");
  }

  private List<String> offTypes() throws Exception {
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
    return off;
  }

  private void setEnabled(boolean enabled) throws Exception {
    mockMvc
        .perform(
            put(URI.create("/api/notifications/settings/MEMBER_JOINED"))
                .header("Authorization", bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"enabled\":" + enabled + "}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.type").value("MEMBER_JOINED"))
        .andExpect(jsonPath("$.data.enabled").value(enabled));
  }

  // 2
  @Test
  void MEMBER_JOINED는_알림과_끈_종류_테이블에_들어간다() {
    // Given
    String type = NotificationType.valueOf("MEMBER_JOINED").name();

    // When
    insertNotification(type, "k1", "2", "2026-12-10 09:00:00");
    insertMute(type);

    // Then
    assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM notification", Integer.class))
        .isEqualTo(1);
    assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM notification_mute", Integer.class))
        .isEqualTo(1);
  }

  // 4
  @Test
  void MEMBER_JOINED를_끄고_다시_켜면_설정_보기에서_그_줄만_false였다가_true가_된다() throws Exception {
    // Given 모두 켜진 회원 1
    // When 끄기
    setEnabled(false);

    // Then
    assertThat(offTypes()).containsExactly("MEMBER_JOINED");

    // When 켜기
    setEnabled(true);

    // Then
    assertThat(offTypes()).isEmpty();
  }

  // 5
  @Test
  void link_id가_활성_회원이면_title은_그_회원_이름이다() throws Exception {
    // Given
    insertMember(2, "김새봄", "ACTIVE");
    insertNotification("MEMBER_JOINED", "k1", "2", "2026-12-10 09:00:00");

    // When
    JsonNode items = list("");

    // Then
    assertThat(items).hasSize(1);
    assertThat(items.get(0).path("type").asText()).isEqualTo("MEMBER_JOINED");
    assertThat(items.get(0).path("title").asText()).isEqualTo("김새봄");
  }

  // 6
  @Test
  void link_id_회원이_INACTIVE면_title은_null이다() throws Exception {
    // Given
    insertMember(2, "김새봄", "INACTIVE");
    insertNotification("MEMBER_JOINED", "k1", "2", "2026-12-10 09:00:00");

    // When
    JsonNode items = list("");

    // Then
    assertThat(items).hasSize(1);
    assertThat(items.get(0).path("title").isNull()).isTrue();
  }

  // 7
  @Test
  void link_id와_같은_값의_공고번호가_있어도_title은_회원_이름이다() throws Exception {
    // Given
    insertMember(2, "김새봄", "ACTIVE");
    jdbc.update("INSERT INTO bid (bid_no) VALUES ('2')");
    jdbc.update(
        "INSERT INTO bid_notice (bid_no, bid_ord, title, raw_json, collected_at)"
            + " VALUES ('2', '000', '공고명이다', '{}', '2026-12-08 09:00:00')");
    insertNotification("MEMBER_JOINED", "k1", "2", "2026-12-10 09:00:00");

    // When
    JsonNode items = list("");

    // Then
    assertThat(items).hasSize(1);
    assertThat(items.get(0).path("title").asText()).isEqualTo("김새봄");
  }

  // 8
  @Test
  void group이_COMMUNITY이면_MEMBER_JOINED만_나오고_안_읽은_전체_수에만_들고_새_댓글_수에는_안_든다() throws Exception {
    // Given
    insertMember(2, "김새봄", "ACTIVE");
    insertNotification("MEMBER_JOINED", "k1", "2", "2026-12-10 09:00:00");
    insertNotification("WATCH_DEADLINE", "k2", "R26BK01736987", "2026-12-10 10:00:00");

    // When
    JsonNode items = list("?group=COMMUNITY");

    // Then
    assertThat(items).hasSize(1);
    assertThat(items.get(0).path("type").asText()).isEqualTo("MEMBER_JOINED");
    mockMvc
        .perform(get("/api/notifications/unread-count").header("Authorization", bearer()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.unreadCount").value(2))
        .andExpect(jsonPath("$.data.commentUnreadCount").value(0));
  }
}
