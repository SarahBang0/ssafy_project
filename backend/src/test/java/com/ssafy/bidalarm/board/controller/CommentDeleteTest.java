package com.ssafy.bidalarm.board.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.board.dto.CommentRow;
import com.ssafy.bidalarm.board.mapper.CommentMapper;
import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * FR-BOARD-04.6 댓글 지우기 DELETE /api/comments/{commentId}. H2 + 고정 시계(KST 2026-12-04 12:00:00.700).
 */
@SpringBootTest
@AutoConfigureMockMvc
class CommentDeleteTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String FORBIDDEN_MSG = "내가 쓴 댓글만 지울 수 있어요";
  private static final String NOT_FOUND_MSG = "댓글을 찾을 수 없어요";
  private static final String INVALID_MSG = ErrorCode.INVALID_INPUT.getDefaultMessage();
  private static final String OLD_DELETED_AT = "2026-12-03 13:00:00";
  private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 4, 12, 0, 0);

  private static final long POST_ID = 7;
  private static final long OTHER_POST_ID = 8;

  /** 하루 전에 쓴 최상위 댓글(쓴 회원 2, MEMBER). */
  private static final long TARGET = 100;

  /** 댓글 100의 답글(쓴 회원 2). */
  private static final long REPLY = 101;

  /** 다른 회원(3)의 최상위 댓글 / 그 답글(회원 1). */
  private static final long OTHER = 102;

  private static final long OTHER_REPLY = 103;

  /** 탈퇴한 회원(4)의 댓글. */
  private static final long GONE = 104;

  /** 회원 2가 쓴, 답글 없는 최상위 댓글. */
  private static final long LONELY = 105;

  private static final long MISSING = 9999;

  @TestConfiguration
  static class TestBeans {
    @Bean
    @Primary
    Clock fixedClock() {
      return Clock.fixed(Instant.parse("2026-12-04T03:00:00.700Z"), KST);
    }
  }

  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired JdbcTemplate jdbc;
  @Autowired SqlSessionTemplate sqlSession;
  @Autowired AccessTokenProvider accessTokenProvider;

  // 6·7번에서만 stub한다. 테스트가 끝나면 Spring이 stub을 되돌린다.
  @MockitoSpyBean CommentMapper commentMapper;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    jdbc.update("INSERT INTO company (id, name) VALUES (20, '라마바설비')");
    jdbc.update("INSERT INTO company (id, name) VALUES (30, '사아자전기')");
    insertMember(1, 10, "owner@member.test", "홍길동", "OWNER", "ACTIVE");
    insertMember(2, 10, "member@member.test", "박둘째", "MEMBER", "ACTIVE");
    insertMember(3, 20, "third@member.test", "최셋째", "OWNER", "ACTIVE");
    insertMember(4, 10, "gone@member.test", "김탈퇴", "OWNER", "INACTIVE");
    insertMember(5, 10, "fifth@member.test", "정다섯", "MEMBER", "ACTIVE");
    insertMember(6, 30, "sixth@member.test", "오여섯", "OWNER", "ACTIVE");
    // 두 글 모두 회원 3(회사 20)이 썼다. 댓글을 쓴 회원 2(회사 10)와 다른 회사다.
    insertPost(POST_ID);
    insertPost(OTHER_POST_ID);
    insertComment(
        TARGET, POST_ID, null, 2, "원래 내용", false, "2026-12-03 12:00:00", "2026-12-03 12:30:45");
    insertComment(
        REPLY, POST_ID, TARGET, 2, "원래 답글", false, "2026-12-03 12:01:00", "2026-12-03 12:31:05");
    insertComment(
        OTHER, POST_ID, null, 3, "남의 댓글", false, "2026-12-03 12:02:00", "2026-12-03 12:32:10");
    insertComment(
        OTHER_REPLY,
        POST_ID,
        OTHER,
        1,
        "남의 답글",
        false,
        "2026-12-03 12:03:00",
        "2026-12-03 12:33:15");
    insertComment(
        GONE, OTHER_POST_ID, null, 4, "탈퇴 댓글", false, "2026-12-03 12:04:00", "2026-12-03 12:34:20");
    insertComment(
        LONELY, POST_ID, null, 2, "혼자 댓글", false, "2026-12-03 12:05:00", "2026-12-03 12:35:25");
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM comment");
    jdbc.update("DELETE FROM post");
    jdbc.update("DELETE FROM refresh_token");
    jdbc.update("DELETE FROM member");
    jdbc.update("DELETE FROM company");
  }

  private void insertMember(
      long id, long companyId, String email, String name, String role, String status) {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (?, ?, ?, 'x', ?, ?, ?)",
        id,
        companyId,
        email,
        name,
        role,
        status);
  }

  private void insertPost(long id) {
    jdbc.update(
        "INSERT INTO post (id, member_id, category, title, content, created_at, updated_at)"
            + " VALUES (?, 3, 'QUESTION', '지역 제한 질문', '본문입니다', '2026-12-03 10:00:00',"
            + " '2026-12-03 10:00:00')",
        id);
  }

  private void insertComment(
      long id,
      long postId,
      Long parentId,
      long memberId,
      String content,
      boolean deleted,
      String createdAt,
      String updatedAt) {
    jdbc.update(
        "INSERT INTO comment (id, post_id, parent_id, member_id, content, deleted_at, created_at,"
            + " updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
        id,
        postId,
        parentId,
        memberId,
        deleted ? "" : content,
        deleted ? OLD_DELETED_AT : null,
        createdAt,
        updatedAt);
  }

  private String access(long memberId, long companyId, String role) {
    return accessTokenProvider.issue(memberId, companyId, role).token();
  }

  private String writer() {
    return access(2, 10, "MEMBER");
  }

  private ResultActions remove(String commentId, String accessToken) throws Exception {
    var request = delete("/api/comments/" + commentId);
    if (accessToken != null) {
      request.header("Authorization", "Bearer " + accessToken);
    }
    return mockMvc.perform(request);
  }

  private ResultActions remove(long commentId, String accessToken) throws Exception {
    return remove(String.valueOf(commentId), accessToken);
  }

  private ResultActions list(String accessToken) throws Exception {
    return mockMvc.perform(
        get("/api/posts/" + POST_ID + "/comments")
            .header("Authorization", "Bearer " + accessToken));
  }

  private JsonNode listData(String accessToken) throws Exception {
    return objectMapper
        .readTree(list(accessToken).andReturn().getResponse().getContentAsString())
        .path("data");
  }

  private JsonNode itemOf(JsonNode items, long commentId) {
    for (JsonNode item : items) {
      if (item.path("commentId").asLong() == commentId) {
        return item;
      }
    }
    return null;
  }

  private List<Long> idsOf(JsonNode items) {
    List<Long> ids = new ArrayList<>();
    for (JsonNode item : items) {
      ids.add(item.path("commentId").asLong());
    }
    return ids;
  }

  private Map<String, Object> row(long commentId) {
    return jdbc.queryForMap("SELECT * FROM comment WHERE id = ?", commentId);
  }

  private List<Map<String, Object>> allRows() {
    return jdbc.queryForList("SELECT * FROM comment ORDER BY id");
  }

  private LocalDateTime dbTime(String column, long commentId) {
    Timestamp t =
        jdbc.queryForObject(
            "SELECT " + column + " FROM comment WHERE id = ?", Timestamp.class, commentId);
    return t.toLocalDateTime();
  }

  private void expectError(ResultActions r, int status, String code, String message)
      throws Exception {
    r.andExpect(status().is(status))
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value(code))
        .andExpect(jsonPath("$.error.message").value(message));
  }

  // 1
  @Test
  void 쓴_회원이_답글_없는_댓글을_지우면_200과_null_data이고_행은_남아_삭제_표시되며_목록에서_사라진다() throws Exception {
    // Given 회원 2가 하루 전에 쓴 답글 없는 댓글(105)
    String token = writer();
    long countBefore = listData(token).path("commentCount").asLong();
    List<Map<String, Object>> before = allRows();
    Map<String, Object> lonelyBefore = row(LONELY);

    // When
    ResultActions result = remove(LONELY, token);

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true));
    result.andExpect(jsonPath("$.data").value(nullValue()));
    JsonNode body = objectMapper.readTree(result.andReturn().getResponse().getContentAsString());
    assertThat(body.has("data")).isTrue();
    Map<String, Object> after = row(LONELY);
    assertThat(dbTime("deleted_at", LONELY)).isEqualTo(NOW);
    assertThat(after.get("CONTENT")).isEqualTo("");
    Map<String, Object> expected = new HashMap<>(lonelyBefore);
    Map<String, Object> actual = new HashMap<>(after);
    for (String changed : List.of("deleted_at", "content")) {
      expected.remove(changed);
      actual.remove(changed);
    }
    assertThat(actual).isEqualTo(expected);
    for (Map<String, Object> b : before) {
      long id = ((Number) b.get("ID")).longValue();
      if (id != LONELY) {
        assertThat(row(id)).isEqualTo(b);
      }
    }
    JsonNode data = listData(token);
    assertThat(idsOf(data.path("items"))).doesNotContain(LONELY);
    assertThat(data.path("commentCount").asLong()).isEqualTo(countBefore - 1);
  }

  // 2
  @Test
  void 답글_있는_댓글을_지우면_삭제된_자리로_남고_답글을_차례로_지우면_자리도_사라지며_매번_댓글수가_준다() throws Exception {
    // Given 회원 2의 댓글(120)과 회원 5가 쓴 답글 2개(121, 122)
    insertComment(
        120, POST_ID, null, 2, "새 댓글", false, "2026-12-03 13:00:00", "2026-12-03 13:00:00");
    insertComment(
        121, POST_ID, 120L, 5, "답글 하나", false, "2026-12-03 13:01:00", "2026-12-03 13:01:00");
    insertComment(
        122, POST_ID, 120L, 5, "답글 둘", false, "2026-12-03 13:02:00", "2026-12-03 13:02:00");
    String top = writer();
    String replier = access(5, 10, "MEMBER");
    long count = listData(top).path("commentCount").asLong();

    // When 최상위 댓글을 지운다
    remove(120, top).andExpect(status().isOk());

    // Then 삭제된 자리로 보이고 답글은 그대로
    JsonNode data = listData(top);
    JsonNode place = itemOf(data.path("items"), 120);
    assertThat(place).isNotNull();
    assertThat(place.path("deleted").asBoolean(false)).isTrue();
    assertThat(place.path("content").isNull()).isTrue();
    assertThat(idsOf(place.path("replies"))).containsExactly(121L, 122L);
    assertThat(data.path("commentCount").asLong()).isEqualTo(count - 1);

    // When 첫 답글을 지운다
    remove(121, replier).andExpect(status().isOk());

    // Then 그 답글만 사라지고 자리는 남는다
    data = listData(top);
    place = itemOf(data.path("items"), 120);
    assertThat(place).isNotNull();
    assertThat(place.path("deleted").asBoolean(false)).isTrue();
    assertThat(idsOf(place.path("replies"))).containsExactly(122L);
    assertThat(data.path("commentCount").asLong()).isEqualTo(count - 2);

    // When 마지막 답글을 지운다
    remove(122, replier).andExpect(status().isOk());

    // Then 자리도 사라진다
    data = listData(top);
    assertThat(itemOf(data.path("items"), 120)).isNull();
    assertThat(data.path("commentCount").asLong()).isEqualTo(count - 3);
  }

  // 3
  @Test
  void 남의_댓글은_다른_회사_같은_회사_구성원_대표_글쓴이_모두_403이고_그대로다() throws Exception {
    // Given 댓글 100은 회원 2(회사 10)가 썼고, 글은 회원 3(회사 20)이 썼다
    String[] tokens = {
      access(6, 30, "OWNER"), // 다른 회사 회원
      access(5, 10, "MEMBER"), // 같은 회사 다른 구성원
      access(1, 10, "OWNER"), // 같은 회사 대표
      access(3, 20, "OWNER"), // 그 글을 쓴 회원
    };
    List<Map<String, Object>> before = allRows();

    for (String token : tokens) {
      // When
      ResultActions result = remove(TARGET, token);

      // Then
      expectError(result, 403, "FORBIDDEN", FORBIDDEN_MSG);
      assertThat(allRows()).isEqualTo(before);
    }
  }

  // 4
  @Test
  void 없는_댓글과_이미_지운_댓글은_404이고_번호가_글자이거나_Long을_넘으면_400이며_처음_지운_시각은_그대로다() throws Exception {
    // Given 12: 지운 자리(남은 답글 23), 13: 지운 댓글, 24: 지운 답글, 32: 남의 지운 댓글
    insertComment(12, POST_ID, null, 2, "", true, "2026-12-03 12:05:00", "2026-12-03 12:05:00");
    insertComment(
        23, POST_ID, 12L, 2, "남은 답글", false, "2026-12-03 12:06:00", "2026-12-03 12:06:00");
    insertComment(13, POST_ID, null, 2, "", true, "2026-12-03 12:07:00", "2026-12-03 12:07:00");
    insertComment(24, POST_ID, TARGET, 2, "", true, "2026-12-03 12:08:00", "2026-12-03 12:08:00");
    insertComment(
        32, OTHER_POST_ID, null, 3, "", true, "2026-12-03 12:09:00", "2026-12-03 12:09:00");
    String token = writer();

    // When / Then 방금 지운 댓글을 다시 지운다 (시계가 고정이라 같은 값이 되니 아래 SQL로 지운 것도 본다)
    remove(LONELY, token).andExpect(status().isOk());
    List<Map<String, Object>> before = allRows();
    expectError(remove(LONELY, token), 404, "COMMENT_NOT_FOUND", NOT_FOUND_MSG);
    assertThat(dbTime("deleted_at", LONELY)).isEqualTo(NOW);

    // 없는 댓글
    for (long missing : new long[] {MISSING, 0, -1}) {
      expectError(remove(missing, token), 404, "COMMENT_NOT_FOUND", NOT_FOUND_MSG);
    }
    // 지운 자리, 지운 댓글, 지운 답글, 남의 지운 댓글
    for (long deleted : new long[] {12, 13, 24, 32}) {
      expectError(remove(deleted, token), 404, "COMMENT_NOT_FOUND", NOT_FOUND_MSG);
      assertThat(dbTime("deleted_at", deleted)).isEqualTo(LocalDateTime.of(2026, 12, 3, 13, 0, 0));
    }
    // 번호가 글자이거나 Long을 넘는다
    expectError(remove("abc", token), 400, "INVALID_INPUT", INVALID_MSG);
    expectError(remove("99999999999999999999", token), 400, "INVALID_INPUT", INVALID_MSG);
    assertThat(allRows()).isEqualTo(before);
  }

  // 5
  @Test
  void 로그인이_없거나_탈퇴한_회원이_자기_댓글_남의_댓글_없는_댓글을_지우면_모두_401이고_댓글은_그대로다() throws Exception {
    // Given 탈퇴한 회원(4)의 남은 Access
    String gone = access(4, 10, "OWNER");
    List<Map<String, Object>> before = allRows();

    // When / Then 로그인 안 함 (회귀 보호)
    remove(String.valueOf(TARGET), null).andExpect(status().isUnauthorized());
    // 탈퇴한 회원이 자기 댓글, 남의 댓글, 없는 댓글
    for (long id : new long[] {GONE, TARGET, MISSING}) {
      remove(id, gone)
          .andExpect(status().isUnauthorized())
          .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    }
    assertThat(allRows()).isEqualTo(before);
  }

  // 6
  @Test
  void 확인한_뒤_지우기_직전에_다른_요청이_먼저_지우면_404이고_먼저_지운_시각이_남는다() throws Exception {
    // Given 서비스가 댓글(100)을 읽은 직후 한 번만 다른 연결로 소프트 삭제한다 (시계와 다른 시각)
    AtomicInteger softDeleted = new AtomicInteger();
    doAnswer(
            invocation -> {
              long id = invocation.getArgument(0);
              // MyBatis 매퍼는 인터페이스라 callRealMethod()를 못 쓴다. 감싸지 않은 매퍼로 실제 조회를 부른다
              CommentRow found = sqlSession.getMapper(CommentMapper.class).findById(id);
              if (id == TARGET && softDeleted.get() == 0) {
                softDeleted.addAndGet(
                    jdbc.update(
                        "UPDATE comment SET deleted_at = '2026-12-04 11:59:59', content = ''"
                            + " WHERE id = ?",
                        TARGET));
              }
              return found;
            })
        .when(commentMapper)
        .findById(org.mockito.ArgumentMatchers.anyLong());
    Map<String, Object> otherBefore = row(OTHER);

    // When
    ResultActions result = remove(TARGET, writer());

    // Then 조건의 deleted_at IS NULL이 막는다
    assertThat(softDeleted.get()).as("먼저 지우기가 실행됐다").isEqualTo(1);
    expectError(result, 404, "COMMENT_NOT_FOUND", NOT_FOUND_MSG);
    assertThat(dbTime("deleted_at", TARGET)).isEqualTo(LocalDateTime.of(2026, 12, 4, 11, 59, 59));
    assertThat(row(TARGET).get("CONTENT")).isEqualTo("");
    assertThat(row(OTHER)).isEqualTo(otherBefore);
  }

  // 7
  @Test
  void 확인한_뒤_지우기_직전에_글쓴이가_바뀌면_404이고_댓글은_그대로다() throws Exception {
    // Given 서비스가 댓글(100)을 읽은 직후 한 번만 글쓴이를 다른 회원(3)으로 바꾼다
    AtomicInteger changed = new AtomicInteger();
    doAnswer(
            invocation -> {
              long id = invocation.getArgument(0);
              CommentRow found = sqlSession.getMapper(CommentMapper.class).findById(id);
              if (id == TARGET && changed.get() == 0) {
                changed.addAndGet(
                    jdbc.update("UPDATE comment SET member_id = 3 WHERE id = ?", TARGET));
              }
              return found;
            })
        .when(commentMapper)
        .findById(org.mockito.ArgumentMatchers.anyLong());

    // When
    ResultActions result = remove(TARGET, writer());

    // Then 조건의 글쓴이 번호가 막는다
    assertThat(changed.get()).as("글쓴이 바꾸기가 실행됐다").isEqualTo(1);
    expectError(result, 404, "COMMENT_NOT_FOUND", NOT_FOUND_MSG);
    Map<String, Object> after = row(TARGET);
    assertThat(after.get("MEMBER_ID")).isEqualTo(3L);
    assertThat(after.get("CONTENT")).isEqualTo("원래 내용");
    assertThat(after.get("DELETED_AT")).isNull();
    assertThat(dbTime("updated_at", TARGET)).isEqualTo(LocalDateTime.of(2026, 12, 3, 12, 30, 45));
  }

  // 8 (회귀 보호: 처음부터 통과한다)
  @Test
  void 최상위_댓글_행을_SQL로_직접_지우면_답글_행도_함께_없어지고_다른_댓글은_그대로다() {
    // Given 최상위 댓글(130)과 답글 2개(131, 132)
    insertComment(130, POST_ID, null, 2, "부모", false, "2026-12-03 14:00:00", "2026-12-03 14:00:00");
    insertComment(
        131, POST_ID, 130L, 2, "답글 하나", false, "2026-12-03 14:01:00", "2026-12-03 14:01:00");
    insertComment(
        132, POST_ID, 130L, 5, "답글 둘", false, "2026-12-03 14:02:00", "2026-12-03 14:02:00");
    List<Map<String, Object>> before = allRows();

    // When
    int deleted = jdbc.update("DELETE FROM comment WHERE id = 130");

    // Then
    assertThat(deleted).isEqualTo(1);
    List<Map<String, Object>> expected = new ArrayList<>();
    for (Map<String, Object> b : before) {
      long id = ((Number) b.get("ID")).longValue();
      if (id != 130 && id != 131 && id != 132) {
        expected.add(b);
      }
    }
    assertThat(allRows()).isEqualTo(expected);
  }
}
