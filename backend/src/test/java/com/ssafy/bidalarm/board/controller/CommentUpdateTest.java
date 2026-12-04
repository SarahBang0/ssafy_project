package com.ssafy.bidalarm.board.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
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

/** FR-BOARD-04.5 댓글 고치기 PUT /api/comments/{commentId}. H2 + 고정 시계(KST 2026-12-04 12:00:00.700). */
@SpringBootTest
@AutoConfigureMockMvc
class CommentUpdateTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String FORBIDDEN_MSG = "내가 쓴 댓글만 고칠 수 있어요";
  private static final String NOT_FOUND_MSG = "댓글을 찾을 수 없어요";
  private static final String EMPTY_MSG = "댓글을 입력해 주세요";
  private static final String LONG_MSG = "댓글은 500자까지 쓸 수 있어요";
  private static final String INVALID_MSG = ErrorCode.INVALID_INPUT.getDefaultMessage();
  private static final String DELETED_AT = "2026-12-03 13:00:00";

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

  // 7·8번에서만 stub한다. 테스트가 끝나면 Spring이 stub을 되돌린다.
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
        deleted ? DELETED_AT : null,
        createdAt,
        updatedAt);
  }

  private String access(long memberId, long companyId, String role) {
    return accessTokenProvider.issue(memberId, companyId, role).token();
  }

  private String writer() {
    return access(2, 10, "MEMBER");
  }

  private Map<String, Object> body(Object content) {
    Map<String, Object> map = new LinkedHashMap<>();
    map.put("content", content);
    return map;
  }

  private ResultActions editRaw(String commentId, String json, String accessToken)
      throws Exception {
    var request = put("/api/comments/" + commentId).contentType(MediaType.APPLICATION_JSON);
    if (json != null) {
      request.content(json);
    }
    if (accessToken != null) {
      request.header("Authorization", "Bearer " + accessToken);
    }
    return mockMvc.perform(request);
  }

  private ResultActions edit(String commentId, Map<String, Object> body, String accessToken)
      throws Exception {
    return editRaw(commentId, objectMapper.writeValueAsString(body), accessToken);
  }

  private ResultActions edit(long commentId, Object content, String accessToken) throws Exception {
    return edit(String.valueOf(commentId), body(content), accessToken);
  }

  private ResultActions list(String accessToken) throws Exception {
    return mockMvc.perform(
        get("/api/posts/" + POST_ID + "/comments")
            .header("Authorization", "Bearer " + accessToken));
  }

  private JsonNode data(ResultActions r) throws Exception {
    return objectMapper.readTree(r.andReturn().getResponse().getContentAsString()).path("data");
  }

  private List<String> keys(JsonNode node) {
    List<String> keys = new ArrayList<>();
    node.fieldNames().forEachRemaining(keys::add);
    return keys;
  }

  private JsonNode itemOf(JsonNode items, long commentId) {
    for (JsonNode item : items) {
      if (item.path("commentId").asLong() == commentId) {
        return item;
      }
    }
    return null;
  }

  /** 목록의 한 줄에서 최상위에만 있는 replies를 뺀 모양. */
  private JsonNode withoutReplies(JsonNode item) {
    ObjectNode copy = item.deepCopy();
    copy.remove("replies");
    return copy;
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
  void 쓴_회원이_댓글과_답글을_고치면_200과_새_값이고_목록에서도_같으며_고친_시각만_바뀐다() throws Exception {
    // Given 회원 2가 하루 전에 쓴 댓글(100)과 그 답글(101)
    String token = writer();

    // 앞뒤 공백과 줄바꿈도 받은 그대로 저장한다 (#697 리뷰)
    String content = "  새 댓글\r\n내용 ";

    // When 댓글을 고친다
    List<Map<String, Object>> beforeTop = allRows();
    ResultActions top = edit(TARGET, content, token);

    // Then
    top.andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.commentId").value(TARGET))
        .andExpect(jsonPath("$.data.parentId").value((Object) null))
        .andExpect(jsonPath("$.data.content").value(content))
        .andExpect(jsonPath("$.data.author.companyId").value(10))
        .andExpect(jsonPath("$.data.author.companyName").value("가나다건설"))
        .andExpect(jsonPath("$.data.author.withdrawn").value(false))
        .andExpect(jsonPath("$.data.mine").value(true))
        .andExpect(jsonPath("$.data.deleted").value(false))
        .andExpect(jsonPath("$.data.createdAt").value("2026-12-03T12:00:00+09:00"))
        .andExpect(jsonPath("$.data.updatedAt").value("2026-12-04T12:00:00+09:00"));
    JsonNode topData = data(top);
    assertThat(keys(topData))
        .containsExactlyInAnyOrder(
            "commentId",
            "parentId",
            "content",
            "author",
            "mine",
            "deleted",
            "createdAt",
            "updatedAt");
    assertThat(keys(topData.path("author")))
        .containsExactlyInAnyOrder("companyId", "companyName", "withdrawn");
    JsonNode listedTop = itemOf(data(list(token)).path("items"), TARGET);
    assertThat(listedTop).isNotNull();
    assertThat(withoutReplies(listedTop)).isEqualTo(topData);
    Map<String, Object> afterTop = row(TARGET);
    assertThat(afterTop.get("CONTENT")).isEqualTo(content);
    assertThat(afterTop.get("MEMBER_ID")).isEqualTo(2L);
    assertThat(afterTop.get("PARENT_ID")).isNull();
    assertThat(dbTime("created_at", TARGET)).isEqualTo(LocalDateTime.of(2026, 12, 3, 12, 0, 0));
    assertThat(dbTime("updated_at", TARGET)).isEqualTo(LocalDateTime.of(2026, 12, 4, 12, 0, 0));
    for (Map<String, Object> before : beforeTop) {
      long id = ((Number) before.get("ID")).longValue();
      if (id != TARGET) {
        assertThat(row(id)).isEqualTo(before);
      }
    }

    // When 답글을 고친다
    List<Map<String, Object>> beforeReply = allRows();
    ResultActions reply = edit(REPLY, "새 답글 내용", token);

    // Then
    reply
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.commentId").value(REPLY))
        .andExpect(jsonPath("$.data.parentId").value(TARGET))
        .andExpect(jsonPath("$.data.content").value("새 답글 내용"))
        .andExpect(jsonPath("$.data.mine").value(true))
        .andExpect(jsonPath("$.data.createdAt").value("2026-12-03T12:01:00+09:00"))
        .andExpect(jsonPath("$.data.updatedAt").value("2026-12-04T12:00:00+09:00"));
    JsonNode replyData = data(reply);
    assertThat(keys(replyData))
        .containsExactlyInAnyOrder(
            "commentId",
            "parentId",
            "content",
            "author",
            "mine",
            "deleted",
            "createdAt",
            "updatedAt");
    JsonNode listedParent = itemOf(data(list(token)).path("items"), TARGET);
    JsonNode listedReply = itemOf(listedParent.path("replies"), REPLY);
    assertThat(listedReply).isEqualTo(replyData);
    Map<String, Object> afterReply = row(REPLY);
    assertThat(afterReply.get("CONTENT")).isEqualTo("새 답글 내용");
    assertThat(afterReply.get("MEMBER_ID")).isEqualTo(2L);
    assertThat(afterReply.get("PARENT_ID")).isEqualTo(TARGET);
    assertThat(dbTime("created_at", REPLY)).isEqualTo(LocalDateTime.of(2026, 12, 3, 12, 1, 0));
    assertThat(dbTime("updated_at", REPLY)).isEqualTo(LocalDateTime.of(2026, 12, 4, 12, 0, 0));
    for (Map<String, Object> before : beforeReply) {
      long id = ((Number) before.get("ID")).longValue();
      if (id != REPLY) {
        assertThat(row(id)).isEqualTo(before);
      }
    }
  }

  // 2
  @Test
  void 지금과_같은_내용도_200이고_고친_시각이_바뀌며_요청에_섞은_memberId와_parentId는_무시한다() throws Exception {
    // Given 회원 2의 댓글(100)과 답글(101)
    String token = writer();

    // When 같은 내용으로 고친다
    ResultActions same = edit(TARGET, "원래 내용", token);

    // Then
    same.andExpect(status().isOk())
        .andExpect(jsonPath("$.data.content").value("원래 내용"))
        .andExpect(jsonPath("$.data.updatedAt").value("2026-12-04T12:00:00+09:00"));
    assertThat(dbTime("updated_at", TARGET)).isEqualTo(LocalDateTime.of(2026, 12, 4, 12, 0, 0));
    assertThat(row(TARGET).get("CONTENT")).isEqualTo("원래 내용");

    // When 답글을 고치면서 남의 memberId와 다른 parentId를 섞는다
    Map<String, Object> mixed = body("섞어 보낸 답글");
    mixed.put("memberId", 3);
    mixed.put("parentId", OTHER);
    ResultActions result = edit(String.valueOf(REPLY), mixed, token);

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.content").value("섞어 보낸 답글"))
        .andExpect(jsonPath("$.data.parentId").value(TARGET))
        .andExpect(jsonPath("$.data.author.companyId").value(10))
        .andExpect(jsonPath("$.data.mine").value(true));
    Map<String, Object> after = row(REPLY);
    assertThat(after.get("MEMBER_ID")).isEqualTo(2L);
    assertThat(after.get("PARENT_ID")).isEqualTo(TARGET);
    assertThat(after.get("CONTENT")).isEqualTo("섞어 보낸 답글");
  }

  // 3
  @Test
  void 남의_댓글은_다른_회사_같은_회사_구성원_대표_글쓴이_모두_403이고_내용이_틀려도_403이며_그대로다() throws Exception {
    // Given 댓글 100은 회원 2(회사 10)가 썼고, 글은 회원 3(회사 20)이 썼다
    String[] tokens = {
      access(6, 30, "OWNER"), // 다른 회사 회원
      access(5, 10, "MEMBER"), // 같은 회사 다른 구성원
      access(1, 10, "OWNER"), // 같은 회사 대표
      access(3, 20, "OWNER"), // 그 글을 쓴 회원
    };
    List<Map<String, Object>> before = allRows();

    for (String token : tokens) {
      // When 맞는 내용
      ResultActions valid = edit(TARGET, "새 내용", token);
      // Then
      expectError(valid, 403, "FORBIDDEN", FORBIDDEN_MSG);
      assertThat(allRows()).isEqualTo(before);

      // When 틀린 내용도 입력 400이 아니라 403
      ResultActions invalid = edit(TARGET, "", token);
      // Then
      expectError(invalid, 403, "FORBIDDEN", FORBIDDEN_MSG);
      assertThat(allRows()).isEqualTo(before);
    }
  }

  // 4
  @Test
  void 쓴_회원이_빈_값_공백뿐_501자를_보내면_댓글_쓰기와_같은_400이고_댓글은_그대로다() throws Exception {
    // Given
    String token = writer();
    List<Map<String, Object>> before = allRows();

    // When / Then
    expectError(edit(TARGET, "", token), 400, "INVALID_INPUT", EMPTY_MSG);
    expectError(edit(TARGET, " \t\n　 ", token), 400, "INVALID_INPUT", EMPTY_MSG);
    expectError(edit(TARGET, "가".repeat(501), token), 400, "INVALID_INPUT", LONG_MSG);
    assertThat(allRows()).isEqualTo(before);
  }

  // 5
  @Test
  void 없는_댓글과_지운_댓글은_404이고_번호가_글자이거나_JSON이_깨지면_400이다() throws Exception {
    // Given 12: 지운 댓글(남은 답글 23 있음), 13: 지운 댓글(답글 없음), 24: 지운 답글, 32: 남의 지운 댓글
    insertComment(12, POST_ID, null, 2, "", true, "2026-12-03 12:05:00", "2026-12-03 12:05:00");
    insertComment(
        23, POST_ID, 12L, 2, "남은 답글", false, "2026-12-03 12:06:00", "2026-12-03 12:06:00");
    insertComment(13, POST_ID, null, 2, "", true, "2026-12-03 12:07:00", "2026-12-03 12:07:00");
    insertComment(24, POST_ID, TARGET, 2, "", true, "2026-12-03 12:08:00", "2026-12-03 12:08:00");
    insertComment(
        32, OTHER_POST_ID, null, 3, "", true, "2026-12-03 12:09:00", "2026-12-03 12:09:00");
    String token = writer();
    List<Map<String, Object>> before = allRows();

    // When / Then 없는 댓글
    for (long missing : new long[] {MISSING, 0, -1}) {
      expectError(edit(missing, "새 내용", token), 404, "COMMENT_NOT_FOUND", NOT_FOUND_MSG);
    }
    // 지운 댓글(답글 있음, 없음), 지운 답글, 남의 지운 댓글
    for (long deleted : new long[] {12, 13, 24, 32}) {
      expectError(edit(deleted, "새 내용", token), 404, "COMMENT_NOT_FOUND", NOT_FOUND_MSG);
    }
    // 번호가 글자
    expectError(edit("abc", body("새 내용"), token), 400, "INVALID_INPUT", INVALID_MSG);
    // 깨진 JSON
    expectError(
        editRaw(String.valueOf(TARGET), "{\"content\":", token), 400, "INVALID_INPUT", INVALID_MSG);
    assertThat(allRows()).isEqualTo(before);
  }

  // 6
  @Test
  void 로그인이_없거나_탈퇴한_회원이_자기_댓글이나_없는_댓글을_고치면_모두_401이고_댓글은_그대로다() throws Exception {
    // Given 탈퇴한 회원(4)의 남은 Access
    String gone = access(4, 10, "OWNER");
    List<Map<String, Object>> before = allRows();

    // When / Then 로그인 안 함 (회귀 보호)
    edit(String.valueOf(TARGET), body("새 내용"), null).andExpect(status().isUnauthorized());
    // 탈퇴한 회원이 자기 댓글
    edit(GONE, "새 내용", gone)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    // 탈퇴한 회원이 없는 댓글
    edit(MISSING, "새 내용", gone)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    assertThat(allRows()).isEqualTo(before);
  }

  // 7
  @Test
  void 확인한_뒤_저장하기_직전에_댓글이_지워지면_404이고_지운_댓글의_본문은_빈_채로_남는다() throws Exception {
    // Given 서비스가 댓글(100)을 읽은 직후 한 번만 다른 연결로 소프트 삭제한다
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
    ResultActions result = edit(TARGET, "새 내용", writer());

    // Then 조건의 deleted_at IS NULL이 막는다
    assertThat(softDeleted.get()).as("댓글 지우기가 실행됐다").isEqualTo(1);
    expectError(result, 404, "COMMENT_NOT_FOUND", NOT_FOUND_MSG);
    Map<String, Object> after = row(TARGET);
    assertThat(after.get("CONTENT")).isEqualTo("");
    assertThat(after.get("DELETED_AT")).isNotNull();
    assertThat(dbTime("updated_at", TARGET)).isEqualTo(LocalDateTime.of(2026, 12, 3, 12, 30, 45));
    assertThat(row(OTHER)).isEqualTo(otherBefore);
  }

  // 8
  @Test
  void 확인한_뒤_저장하기_직전에_글쓴이가_바뀌면_404이고_댓글은_그대로다() throws Exception {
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
    ResultActions result = edit(TARGET, "새 내용", writer());

    // Then 조건의 글쓴이 번호가 막는다
    assertThat(changed.get()).as("글쓴이 바꾸기가 실행됐다").isEqualTo(1);
    expectError(result, 404, "COMMENT_NOT_FOUND", NOT_FOUND_MSG);
    Map<String, Object> after = row(TARGET);
    assertThat(after.get("MEMBER_ID")).isEqualTo(3L);
    assertThat(after.get("CONTENT")).isEqualTo("원래 내용");
    assertThat(dbTime("updated_at", TARGET)).isEqualTo(LocalDateTime.of(2026, 12, 3, 12, 30, 45));
  }
}
