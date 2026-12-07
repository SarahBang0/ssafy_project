package com.ssafy.bidalarm.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** FR-NOTI-01.5 새 댓글 알림 1~5번. 실제 댓글 API(H2). A=1(글쓴이), B=2, C=3, D=4(탈퇴). */
@SpringBootTest
@AutoConfigureMockMvc
class CommentNotificationTest {

  private static final long POST_ID = 7;

  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired JdbcTemplate jdbc;
  @Autowired AccessTokenProvider accessTokenProvider;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    insertMember(1, "a@noti.test", "ACTIVE");
    insertMember(2, "b@noti.test", "ACTIVE");
    insertMember(3, "c@noti.test", "ACTIVE");
    insertMember(4, "d@noti.test", "INACTIVE");
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM notification");
    jdbc.update("DELETE FROM comment");
    jdbc.update("DELETE FROM post");
    jdbc.update("DELETE FROM refresh_token");
    jdbc.update("DELETE FROM member");
    jdbc.update("DELETE FROM company");
  }

  private void insertMember(long id, String email, String status) {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (?, 10, ?, 'x', '회원', 'MEMBER', ?)",
        id,
        email,
        status);
  }

  private void insertPostBy(long memberId) {
    String t = "2026-12-03 10:00:00";
    jdbc.update(
        "INSERT INTO post (id, member_id, category, title, content, created_at, updated_at)"
            + " VALUES (?, ?, 'QUESTION', '질문', '본문', ?, ?)",
        POST_ID,
        memberId,
        t,
        t);
  }

  private void insertComment(long id, long memberId) {
    String t = "2026-12-03 10:00:00";
    jdbc.update(
        "INSERT INTO comment (id, post_id, parent_id, member_id, content, created_at, updated_at)"
            + " VALUES (?, ?, NULL, ?, '댓글', ?, ?)",
        id,
        POST_ID,
        memberId,
        t,
        t);
  }

  private long write(long memberId, String content, Long parentId) throws Exception {
    String token = accessTokenProvider.issue(memberId, 10, "MEMBER").token();
    Map<String, Object> body = new java.util.LinkedHashMap<>();
    body.put("content", content);
    body.put("parentId", parentId);
    ResultActions r =
        mockMvc.perform(
            post("/api/posts/" + POST_ID + "/comments")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body))
                .header("Authorization", "Bearer " + token));
    r.andExpect(status().isCreated());
    return objectMapper
        .readTree(r.andReturn().getResponse().getContentAsString())
        .path("data")
        .path("commentId")
        .asLong();
  }

  private List<Map<String, Object>> notificationsOf(long memberId) {
    return jdbc.queryForList(
        "SELECT type, target_key, link_id FROM notification WHERE member_id = ? ORDER BY id",
        memberId);
  }

  // 1
  @Test
  void 다른_회원이_내_글에_댓글을_쓰면_글쓴이에게_COMMENT_NEW_알림이_하나_생긴다() throws Exception {
    // Given A의 글
    insertPostBy(1);

    // When B가 댓글
    long commentId = write(2, "첫 댓글", null);

    // Then
    List<Map<String, Object>> rows = notificationsOf(1);
    assertThat(rows).hasSize(1);
    assertThat(rows.get(0).get("TYPE")).isEqualTo("COMMENT_NEW");
    assertThat(rows.get(0).get("TARGET_KEY")).isEqualTo(String.valueOf(commentId));
    assertThat(rows.get(0).get("LINK_ID")).isEqualTo(String.valueOf(POST_ID));
  }

  // 2
  @Test
  void 같은_회원이_댓글을_둘_쓰면_글쓴이에게_알림이_둘이다() throws Exception {
    // Given
    insertPostBy(1);

    // When
    write(2, "하나", null);
    write(2, "둘", null);

    // Then
    assertThat(notificationsOf(1)).hasSize(2);
  }

  // 3
  @Test
  void 글쓴이가_자기_글에_댓글을_쓰거나_자기_댓글에_답글을_써도_알림이_없다() throws Exception {
    // Given A의 글, A의 댓글 11
    insertPostBy(1);
    insertComment(11, 1);

    // When
    write(1, "자기 글에 댓글", null);
    write(1, "자기 댓글에 답글", 11L);

    // Then
    assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM notification", Integer.class)).isZero();
  }

  // 4
  @Test
  void C의_댓글에_B가_답글을_쓰면_글쓴이에게_알림이_하나이고_C에게는_없다() throws Exception {
    // Given 글쓴이 A, C의 댓글 11
    insertPostBy(1);
    insertComment(11, 3);

    // When B가 답글
    long replyId = write(2, "답글", 11L);

    // Then 표 4번 그대로: A에게 1건, C에게는 없음
    List<Map<String, Object>> rows = notificationsOf(1);
    assertThat(rows).hasSize(1);
    assertThat(rows.get(0).get("TARGET_KEY")).isEqualTo(String.valueOf(replyId));
    assertThat(notificationsOf(3)).isEmpty();
  }

  // 5
  @Test
  void 글쓴이가_탈퇴했으면_알림은_없고_댓글은_저장된다() throws Exception {
    // Given 탈퇴한 D의 글
    insertPostBy(4);

    // When
    write(2, "댓글", null);

    // Then
    assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM notification", Integer.class)).isZero();
    assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM comment", Integer.class)).isEqualTo(1);
  }
}
