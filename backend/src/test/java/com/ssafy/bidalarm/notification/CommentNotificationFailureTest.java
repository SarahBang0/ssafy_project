package com.ssafy.bidalarm.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import com.ssafy.bidalarm.notification.service.CommentNotifier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** FR-NOTI-01.5 6번. 알림 만들기가 예외를 던져도 댓글 쓰기는 201. */
@SpringBootTest
@AutoConfigureMockMvc
class CommentNotificationFailureTest {

  @Autowired MockMvc mockMvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired AccessTokenProvider accessTokenProvider;

  @MockitoBean CommentNotifier commentNotifier;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    for (long id : new long[] {1, 2}) {
      jdbc.update(
          "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
              + " VALUES (?, 10, ?, 'x', '회원', 'MEMBER', 'ACTIVE')",
          id,
          id + "@fail.test");
    }
    jdbc.update(
        "INSERT INTO post (id, member_id, category, title, content, created_at, updated_at)"
            + " VALUES (7, 1, 'QUESTION', '질문', '본문', '2026-12-03 10:00:00',"
            + " '2026-12-03 10:00:00')");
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

  // 6
  @Test
  void 알림_만들기가_예외를_던져도_댓글은_201로_저장된다() throws Exception {
    // Given
    doThrow(new RuntimeException("알림 실패"))
        .when(commentNotifier)
        .notifyNewComment(anyLong(), anyLong(), anyLong());
    String token = accessTokenProvider.issue(2, 10, "MEMBER").token();

    // When
    mockMvc
        .perform(
            post("/api/posts/7/comments")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"content\":\"댓글\"}")
                .header("Authorization", "Bearer " + token))
        // Then
        .andExpect(status().isCreated());
    assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM comment", Integer.class)).isEqualTo(1);
  }
}
