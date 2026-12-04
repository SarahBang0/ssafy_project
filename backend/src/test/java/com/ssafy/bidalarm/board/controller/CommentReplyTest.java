package com.ssafy.bidalarm.board.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.board.dto.CommentRow;
import com.ssafy.bidalarm.board.mapper.CommentMapper;
import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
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
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * FR-BOARD-04.4 답글 쓰기 POST /api/posts/{postId}/comments 에 parentId. H2 + 고정 시계(KST 2026-12-04
 * 12:00:00.700).
 */
@SpringBootTest
@AutoConfigureMockMvc
class CommentReplyTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final long POST_ID = 7;
  private static final long OTHER_POST_ID = 8;
  private static final long MISSING_POST = 9999;
  private static final String OLD = "2026-12-03 10:00:00";
  private static final String DELETED_AT = "2026-12-03 12:00:00";
  private static final String REPLY_ON_REPLY_MSG = "답글에는 답글을 달 수 없어요";
  private static final String COMMENT_NOT_FOUND_MSG = "댓글을 찾을 수 없어요";
  private static final String POST_NOT_FOUND_MSG = "글을 찾을 수 없어요";
  private static final String LONG_MSG = "댓글은 500자까지 쓸 수 있어요";
  private static final String EMPTY_MSG = "댓글을 입력해 주세요";
  private static final String INVALID_MSG = ErrorCode.INVALID_INPUT.getDefaultMessage();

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

  // 7번에서만 stub한다. 테스트가 끝나면 Spring이 stub을 되돌린다.
  @MockitoSpyBean CommentMapper commentMapper;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    jdbc.update("INSERT INTO company (id, name) VALUES (20, '라마바설비')");
    insertMember(1, 10, "owner@member.test", "홍길동", "OWNER", "ACTIVE");
    insertMember(2, 10, "member@member.test", "박둘째", "MEMBER", "ACTIVE");
    insertMember(3, 20, "third@member.test", "최셋째", "OWNER", "ACTIVE");
    insertMember(4, 10, "gone@member.test", "김탈퇴", "OWNER", "INACTIVE");
    insertPost(POST_ID);
    insertPost(OTHER_POST_ID);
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
            + " VALUES (?, 3, 'QUESTION', '지역 제한 질문', '본문입니다', ?, ?)",
        id,
        OLD,
        OLD);
  }

  private void insertComment(
      long id, long postId, Long parentId, long memberId, String createdAt, boolean deleted) {
    jdbc.update(
        "INSERT INTO comment (id, post_id, parent_id, member_id, content, deleted_at, created_at,"
            + " updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
        id,
        postId,
        parentId,
        memberId,
        deleted ? "" : "댓글 " + id,
        deleted ? DELETED_AT : null,
        createdAt,
        createdAt);
  }

  private void insertComment(long id, long postId, Long parentId, long memberId, String createdAt) {
    insertComment(id, postId, parentId, memberId, createdAt, false);
  }

  private String second(int offsetSeconds) {
    return String.format("2026-12-03 10:%02d:%02d", offsetSeconds / 60, offsetSeconds % 60);
  }

  /** 글 7: 최상위 11(답글 21·22, 이미 있음), 글 8: 최상위 31과 그 답글 33. */
  private void insertBaseComments() {
    insertComment(11, POST_ID, null, 2, second(1));
    insertComment(21, POST_ID, 11L, 2, second(21));
    insertComment(22, POST_ID, 11L, 3, second(22));
    insertComment(31, OTHER_POST_ID, null, 3, second(31));
    insertComment(33, OTHER_POST_ID, 31L, 3, second(33));
  }

  private String access(long memberId, long companyId, String role) {
    return accessTokenProvider.issue(memberId, companyId, role).token();
  }

  private String owner() {
    return access(1, 10, "OWNER");
  }

  private Map<String, Object> body(Object content, Object parentId) {
    Map<String, Object> map = new LinkedHashMap<>();
    map.put("content", content);
    map.put("parentId", parentId);
    return map;
  }

  private ResultActions writeRaw(String postId, String json, String accessToken) throws Exception {
    var request =
        post("/api/posts/" + postId + "/comments").contentType(MediaType.APPLICATION_JSON);
    request.content(json);
    if (accessToken != null) {
      request.header("Authorization", "Bearer " + accessToken);
    }
    return mockMvc.perform(request);
  }

  private ResultActions write(String postId, Object content, Object parentId, String token)
      throws Exception {
    return writeRaw(postId, objectMapper.writeValueAsString(body(content, parentId)), token);
  }

  private ResultActions reply(Object content, Object parentId) throws Exception {
    return write(String.valueOf(POST_ID), content, parentId, owner());
  }

  private ResultActions list(int page) throws Exception {
    return mockMvc.perform(
        get("/api/posts/" + POST_ID + "/comments?page=" + page)
            .header("Authorization", "Bearer " + owner()));
  }

  private JsonNode data(ResultActions r) throws Exception {
    return objectMapper.readTree(r.andReturn().getResponse().getContentAsString()).path("data");
  }

  private List<Long> ids(JsonNode array) {
    List<Long> ids = new ArrayList<>();
    array.forEach(item -> ids.add(item.path("commentId").asLong()));
    return ids;
  }

  private JsonNode itemOf(JsonNode items, long commentId) {
    for (JsonNode item : items) {
      if (item.path("commentId").asLong() == commentId) {
        return item;
      }
    }
    return null;
  }

  private int commentCount() {
    return jdbc.queryForObject("SELECT COUNT(*) FROM comment", Integer.class);
  }

  private void expectError(ResultActions result, int status, String code, String message)
      throws Exception {
    result
        .andExpect(status().is(status))
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value(code))
        .andExpect(jsonPath("$.error.message").value(message));
  }

  // 1
  @Test
  void 답글이_있는_댓글에_답글을_쓰면_201과_parentId이고_replies_맨_뒤이며_null이나_없으면_최상위다() throws Exception {
    // Given 댓글 11에 이미 있는 답글 21·22 (시각은 고정 시계보다 앞)
    insertBaseComments();

    // When
    ResultActions result = reply("새 답글", 11);

    // Then
    result
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.parentId").value(11))
        .andExpect(jsonPath("$.data.content").value("새 답글"));
    long newId = data(result).path("commentId").asLong();
    Map<String, Object> row = jdbc.queryForMap("SELECT * FROM comment WHERE id = ?", newId);
    assertThat(row.get("PARENT_ID")).isEqualTo(11L);
    assertThat(row.get("POST_ID")).isEqualTo(POST_ID);
    JsonNode top = itemOf(data(list(1)).path("items"), 11);
    assertThat(top).isNotNull();
    assertThat(ids(top.path("replies"))).containsExactly(21L, 22L, newId);

    // When parentId가 null이거나 키가 없으면
    ResultActions withNull = reply("최상위 하나", null);
    ResultActions without = writeRaw(String.valueOf(POST_ID), "{\"content\":\"최상위 둘\"}", owner());

    // Then
    withNull
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.data.parentId").value((Object) null));
    without
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.data.parentId").value((Object) null));
    JsonNode items = data(list(1)).path("items");
    assertThat(itemOf(items, data(withNull).path("commentId").asLong())).isNotNull();
    assertThat(itemOf(items, data(without).path("commentId").asLong())).isNotNull();
  }

  // 2
  @Test
  void 부모가_답글이거나_다른_글의_댓글_답글이면_400이고_댓글은_늘지_않는다() throws Exception {
    // Given
    insertBaseComments();
    int before = commentCount();

    // When / Then 부모가 답글
    expectError(reply("답글", 22), 400, "INVALID_INPUT", REPLY_ON_REPLY_MSG);
    // 다른 글의 댓글, 다른 글의 답글 → 기본 문구
    expectError(reply("답글", 31), 400, "INVALID_INPUT", INVALID_MSG);
    expectError(reply("답글", 33), 400, "INVALID_INPUT", INVALID_MSG);
    assertThat(commentCount()).isEqualTo(before);
  }

  // 3
  @Test
  void parentId가_글자이거나_Long을_넘으면_있는_글_없는_글_탈퇴한_회원_모두_400이다() throws Exception {
    // Given
    insertBaseComments();
    int before = commentCount();
    String[] parents = {"\"abc\"", "9223372036854775808"};

    for (String parent : parents) {
      String json = "{\"content\":\"답글\",\"parentId\":" + parent + "}";
      // When / Then 있는 글
      expectError(
          writeRaw(String.valueOf(POST_ID), json, owner()), 400, "INVALID_INPUT", INVALID_MSG);
      // 없는 글
      expectError(
          writeRaw(String.valueOf(MISSING_POST), json, owner()), 400, "INVALID_INPUT", INVALID_MSG);
      // 탈퇴한 회원의 남은 Access
      expectError(
          writeRaw(String.valueOf(POST_ID), json, access(4, 10, "OWNER")),
          400,
          "INVALID_INPUT",
          INVALID_MSG);
    }
    // 글 번호가 글자이거나 Long을 넘을 때, 깨진 JSON일 때도 탈퇴한 회원까지 모두 400 (#688 리뷰)
    String valid = "{\"content\":\"답글\"}";
    for (String token : new String[] {owner(), access(4, 10, "OWNER")}) {
      expectError(writeRaw("abc", valid, token), 400, "INVALID_INPUT", INVALID_MSG);
      expectError(writeRaw("9223372036854775808", valid, token), 400, "INVALID_INPUT", INVALID_MSG);
      expectError(
          writeRaw(String.valueOf(POST_ID), "{\"content\":", token),
          400,
          "INVALID_INPUT",
          INVALID_MSG);
    }
    assertThat(commentCount()).isEqualTo(before);

    // 빈 글자는 null(최상위)로, 소수는 정수로 바뀐다 (#694 리뷰, 정한 것 9번)
    reply("최상위", "")
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.data.parentId").value((Object) null));
    reply("답글", 11.9)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.data.parentId").value(11));
  }

  // 4
  @Test
  void 부모가_없거나_지웠으면_404_COMMENT_NOT_FOUND이고_글이_없으면_POST_NOT_FOUND다() throws Exception {
    // Given 12: 지운 댓글(남은 답글 23 있음), 13: 지운 댓글(답글 없음), 24: 지운 답글, 32: 다른 글의 지운 댓글
    insertBaseComments();
    insertComment(12, POST_ID, null, 2, second(2), true);
    insertComment(23, POST_ID, 12L, 2, second(23));
    insertComment(13, POST_ID, null, 2, second(3), true);
    insertComment(24, POST_ID, 11L, 2, second(24), true);
    insertComment(32, OTHER_POST_ID, null, 3, second(32), true);
    int before = commentCount();

    // When / Then
    for (long parent : new long[] {999, 0, -1, 12, 13, 24, 32}) {
      expectError(reply("답글", parent), 404, "COMMENT_NOT_FOUND", COMMENT_NOT_FOUND_MSG);
    }
    // 글도 없으면 POST_NOT_FOUND가 먼저
    expectError(
        write(String.valueOf(MISSING_POST), "답글", 999, owner()),
        404,
        "POST_NOT_FOUND",
        POST_NOT_FOUND_MSG);
    assertThat(commentCount()).isEqualTo(before);
  }

  // 5
  @Test
  void 틀린_부모는_내용이_비어도_부모_오류가_먼저이고_맞는_부모에_틀린_내용은_04_3과_같은_400이며_댓글은_늘지_않는다() throws Exception {
    // Given 12: 지운 댓글
    insertBaseComments();
    insertComment(12, POST_ID, null, 2, second(2), true);
    int before = commentCount();

    // When / Then 틀린 부모 + 빈 내용
    expectError(reply("", 22), 400, "INVALID_INPUT", REPLY_ON_REPLY_MSG);
    expectError(reply("", 31), 400, "INVALID_INPUT", INVALID_MSG);
    expectError(reply("", 999), 404, "COMMENT_NOT_FOUND", COMMENT_NOT_FOUND_MSG);
    expectError(reply("", 12), 404, "COMMENT_NOT_FOUND", COMMENT_NOT_FOUND_MSG);
    // 맞는 부모 + 틀린 내용
    expectError(reply("", 11), 400, "INVALID_INPUT", EMPTY_MSG);
    expectError(reply("가".repeat(501), 11), 400, "INVALID_INPUT", LONG_MSG);
    // 탈퇴한 회원은 부모가 틀려도 401이 먼저 (#694 리뷰)
    for (long parent : new long[] {999, 22}) {
      write(String.valueOf(POST_ID), "답글", parent, access(4, 10, "OWNER"))
          .andExpect(status().isUnauthorized())
          .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    }
    assertThat(commentCount()).isEqualTo(before);
  }

  // 6
  @Test
  void 탈퇴한_회원의_댓글에도_답글을_쓸_수_있다() throws Exception {
    // Given 탈퇴한 회원(4)의 댓글 41
    insertBaseComments();
    insertComment(41, POST_ID, null, 4, second(41));

    // When
    ResultActions result = reply("답글", 41);

    // Then
    result.andExpect(status().isCreated()).andExpect(jsonPath("$.data.parentId").value(41));
  }

  // 7
  @Test
  void 부모를_확인한_직후_부모가_지워져도_201이고_삭제된_자리_아래에_보이며_글이_지워지면_404다() throws Exception {
    // Given 부모(11)를 읽어 준 직후에만 부모를 소프트 삭제한다. 새 댓글을 다시 읽는 findById는 그대로
    insertBaseComments();
    AtomicInteger softDeleted = new AtomicInteger();
    doAnswer(
            invocation -> {
              long id = invocation.getArgument(0);
              CommentRow found = sqlSession.getMapper(CommentMapper.class).findById(id);
              if (id == 11) {
                softDeleted.addAndGet(
                    jdbc.update(
                        "UPDATE comment SET deleted_at = '2026-12-04 11:59:59', content = ''"
                            + " WHERE id = 11"));
              }
              return found;
            })
        .when(commentMapper)
        .findById(anyLong());

    // When
    ResultActions result = reply("새 답글", 11);

    // Then 부모는 삭제된 자리로, 답글은 그 아래에
    assertThat(softDeleted.get()).as("부모 지우기가 실행됐다").isEqualTo(1);
    result.andExpect(status().isCreated()).andExpect(jsonPath("$.data.parentId").value(11));
    long newId = data(result).path("commentId").asLong();
    JsonNode place = itemOf(data(list(1)).path("items"), 11);
    assertThat(place).isNotNull();
    assertThat(place.path("deleted").asBoolean(false)).isTrue();
    assertThat(ids(place.path("replies"))).contains(newId);

    // Given 둘째 상황: 데이터를 다시 깔고, 부모(11)를 읽어 준 직후 글 7을 지운다
    jdbc.update("DELETE FROM comment");
    insertBaseComments();
    AtomicInteger deleted = new AtomicInteger();
    doAnswer(
            invocation -> {
              long id = invocation.getArgument(0);
              CommentRow found = sqlSession.getMapper(CommentMapper.class).findById(id);
              if (id == 11) {
                deleted.addAndGet(jdbc.update("DELETE FROM post WHERE id = ?", POST_ID));
              }
              return found;
            })
        .when(commentMapper)
        .findById(anyLong());

    // When
    ResultActions gone = reply("새 답글", 11);

    // Then
    assertThat(deleted.get()).as("글 지우기가 실행됐다").isEqualTo(1);
    expectError(gone, 404, "POST_NOT_FOUND", POST_NOT_FOUND_MSG);
    assertThat(
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM comment WHERE post_id = ?", Integer.class, POST_ID))
        .isZero();
  }

  // 8
  @Test
  void 댓글_21개_중_21번째에_답글을_쓰면_2쪽의_그_댓글_아래에_보이고_1쪽에는_없다() throws Exception {
    // Given 최상위 21개 (id 1..21)
    for (int i = 1; i <= 21; i++) {
      insertComment(i, POST_ID, null, 2, second(i));
    }

    // When
    ResultActions result = reply("21번째에 답글", 21);

    // Then
    result.andExpect(status().isCreated());
    long newId = data(result).path("commentId").asLong();
    JsonNode page1 = data(list(1)).path("items");
    JsonNode page2 = data(list(2)).path("items");
    assertThat(page1).hasSize(20);
    assertThat(page2).hasSize(1);
    assertThat(ids(page2.get(0).path("replies"))).containsExactly(newId);
    for (JsonNode item : page1) {
      assertThat(ids(item.path("replies"))).doesNotContain(newId);
    }
    assertThat(itemOf(page1, newId)).isNull();
  }
}
