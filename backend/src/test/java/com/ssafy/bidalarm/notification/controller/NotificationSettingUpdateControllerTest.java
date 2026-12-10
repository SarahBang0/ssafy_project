package com.ssafy.bidalarm.notification.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import java.net.URI;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** FR-NOTI-04.4 PUT /api/notifications/settings/{type}. 회원 1=ACTIVE, 4=탈퇴(INACTIVE). */
@SpringBootTest
@AutoConfigureMockMvc
class NotificationSettingUpdateControllerTest {

  private static final String BASE = "/api/notifications/settings/";

  @Autowired MockMvc mockMvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired AccessTokenProvider accessTokenProvider;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    insertMember(1, "ACTIVE");
    insertMember(4, "INACTIVE");
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void insertMember(long id, String status) {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (?, 10, ?, 'x', '홍길동', 'OWNER', ?)",
        id,
        "m" + id + "@member.test",
        status);
  }

  private void clean() {
    jdbc.update("DELETE FROM notification_mute");
    jdbc.update("DELETE FROM refresh_token");
    jdbc.update("DELETE FROM member");
    jdbc.update("DELETE FROM company");
  }

  private String bearer(long memberId) {
    return "Bearer " + accessTokenProvider.issue(memberId, 10, "OWNER").token();
  }

  private MockHttpServletRequestBuilder putJson(String path, String body, long memberId) {
    MockHttpServletRequestBuilder b =
        put(URI.create(BASE + path))
            .header("Authorization", bearer(memberId))
            .contentType(MediaType.APPLICATION_JSON);
    return body == null ? b : b.content(body);
  }

  private void mute(long memberId, String type) {
    jdbc.update(
        "INSERT INTO notification_mute (member_id, type, created_at) VALUES (?, ?, NOW())",
        memberId,
        type);
  }

  private int muteCount() {
    return jdbc.queryForObject("SELECT COUNT(*) FROM notification_mute", Integer.class);
  }

  // 1
  @Test
  void 종류를_끄면_200과_type_enabled_false를_돌려주고_끈_행이_1개다() throws Exception {
    // Given 모두 켜진 회원 1
    // When / Then
    mockMvc
        .perform(putJson("WATCH_CHANGED", "{\"enabled\":false}", 1))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.type").value("WATCH_CHANGED"))
        .andExpect(jsonPath("$.data.enabled").value(false));
    assertThat(muteCount()).isEqualTo(1);
  }

  // 2
  @Test
  void 같은_끄기를_한_번_더_보내도_200이고_행은_1개다() throws Exception {
    // Given 이미 한 번 끔
    mockMvc.perform(putJson("WATCH_CHANGED", "{\"enabled\":false}", 1)).andExpect(status().isOk());
    // When / Then
    mockMvc.perform(putJson("WATCH_CHANGED", "{\"enabled\":false}", 1)).andExpect(status().isOk());
    assertThat(muteCount()).isEqualTo(1);
  }

  // 3
  @Test
  void 끈_종류를_켜면_200과_enabled_true를_돌려주고_행이_지워진다() throws Exception {
    // Given 끈 종류
    mute(1, "WATCH_CHANGED");
    // When / Then
    mockMvc
        .perform(putJson("WATCH_CHANGED", "{\"enabled\":true}", 1))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.type").value("WATCH_CHANGED"))
        .andExpect(jsonPath("$.data.enabled").value(true));
    assertThat(muteCount()).isZero();
  }

  // 4
  @Test
  void 끈_적_없는_종류를_켜도_200이다() throws Exception {
    // Given 끈 행 없음
    // When / Then
    mockMvc
        .perform(putJson("WATCH_CHANGED", "{\"enabled\":true}", 1))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.enabled").value(true));
  }

  // 5
  @ParameterizedTest
  @ValueSource(strings = {"watch_changed", "FOO", "%20WATCH_CHANGED"})
  void 주소의_종류가_틀리면_400_INVALID_INPUT이다(String path) throws Exception {
    // Given 올바른 본문
    // When / Then
    mockMvc
        .perform(putJson(path, "{\"enabled\":false}", 1))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
    assertThat(muteCount()).isZero();
  }

  // 6
  @ParameterizedTest
  @ValueSource(
      strings = {
        "<NONE>",
        "{",
        "{}",
        "{\"enabled\":\"false\"}",
        "{\"enabled\":1}",
        "{\"enabled\":\"\"}",
        "{\"enabled\":null}"
      })
  void 본문이_틀리면_400_INVALID_INPUT이다(String body) throws Exception {
    // Given 올바른 종류
    // When / Then
    mockMvc
        .perform(putJson("WATCH_CHANGED", "<NONE>".equals(body) ? null : body, 1))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }

  // 7
  @Test
  void 끈_상태에서_잘못된_본문은_400이고_끈_행은_그대로다() throws Exception {
    // Given 끈 종류
    mute(1, "WATCH_CHANGED");
    // When / Then
    mockMvc
        .perform(putJson("WATCH_CHANGED", "{\"enabled\":\"true\"}", 1))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
    assertThat(muteCount()).isEqualTo(1);
  }

  // 8
  @Test
  void 주소와_본문이_둘_다_틀려도_400_하나다() throws Exception {
    // Given 틀린 주소 + 틀린 본문
    // When / Then
    mockMvc
        .perform(putJson("FOO", "{", 1))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }

  // 9
  @Test
  void Access_없이_부르면_401_UNAUTHORIZED다() throws Exception {
    // Given 헤더 없음
    // When / Then
    mockMvc
        .perform(
            put(URI.create(BASE + "WATCH_CHANGED"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"enabled\":false}"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
  }

  // 10
  @Test
  void 탈퇴_회원이_부르면_401이고_행이_생기지_않는다() throws Exception {
    // Given 탈퇴 회원 4의 Access
    // When / Then
    mockMvc
        .perform(putJson("WATCH_CHANGED", "{\"enabled\":false}", 4))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    assertThat(muteCount()).isZero();
  }

  // 11
  @Test
  void Access_없고_주소도_틀리면_401이_먼저다() throws Exception {
    // Given 헤더 없음 + 틀린 주소
    // When / Then
    mockMvc
        .perform(
            put(URI.create(BASE + "FOO"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"enabled\":false}"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
  }

  // 12 (리뷰 반영)
  @Test
  void 탈퇴_회원이_깨진_본문으로_불러도_401이_먼저고_행이_생기지_않는다() throws Exception {
    // Given 탈퇴 회원 4의 Access + 해석할 수 없는 본문
    // When / Then
    mockMvc
        .perform(putJson("WATCH_CHANGED", "{", 4))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    assertThat(muteCount()).isZero();
  }
}
