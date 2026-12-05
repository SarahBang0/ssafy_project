package com.ssafy.bidalarm.board.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.board.mapper.CommentMapper;
import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** FR-BOARD-04.1 댓글 목록 GET /api/posts/{postId}/comments. H2 + 고정 시계(KST 2026-12-04 10:00). */
@SpringBootTest
@AutoConfigureMockMvc
class CommentListTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final long POST_ID = 7;
  private static final long OTHER_POST_ID = 8;
  private static final String WRITER_NAME = "홍길동";
  private static final String WRITER_EMAIL = "hong@writer.test";
  private static final String T = "2026-12-03 10:00:00";

  @TestConfiguration
  static class TestBeans {
    @Bean
    @Primary
    Clock fixedClock() {
      return Clock.fixed(Instant.parse("2026-12-04T01:00:00Z"), KST);
    }
  }

  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired JdbcTemplate jdbc;
  @Autowired SqlSessionTemplate sqlSession;
  @Autowired AccessTokenProvider accessTokenProvider;

  @Value("${auth.jwt.secret}")
  String secret;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    jdbc.update("INSERT INTO company (id, name) VALUES (20, '라마바설비')");
    insertMember(1, 10, WRITER_EMAIL, WRITER_NAME, "OWNER", "ACTIVE");
    insertMember(2, 10, "other@member.test", "박둘째", "MEMBER", "ACTIVE");
    insertMember(3, 20, "third@member.test", "최셋째", "OWNER", "ACTIVE");
    insertPost(POST_ID, 1);
    insertPost(OTHER_POST_ID, 2);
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

  private void insertPost(long id, long memberId) {
    jdbc.update(
        "INSERT INTO post (id, member_id, category, title, content, created_at, updated_at)"
            + " VALUES (?, ?, 'QUESTION', '지역 제한 질문', '본문입니다', ?, ?)",
        id,
        memberId,
        T,
        T);
  }

  private void insertComment(
      long id,
      long postId,
      Long parentId,
      long memberId,
      String content,
      String createdAt,
      String updatedAt) {
    jdbc.update(
        "INSERT INTO comment (id, post_id, parent_id, member_id, content, created_at, updated_at)"
            + " VALUES (?, ?, ?, ?, ?, ?, ?)",
        id,
        postId,
        parentId,
        memberId,
        content,
        createdAt,
        updatedAt);
  }

  private void insertComment(
      long id, long postId, Long parentId, long memberId, String content, String createdAt) {
    insertComment(id, postId, parentId, memberId, content, createdAt, createdAt);
  }

  private String access(long memberId, long companyId) {
    return accessTokenProvider.issue(memberId, companyId, "OWNER").token();
  }

  private ResultActions list(String postId, String accessToken) throws Exception {
    var request = get("/api/posts/" + postId + "/comments");
    if (accessToken != null) {
      request.header("Authorization", "Bearer " + accessToken);
    }
    return mockMvc.perform(request);
  }

  private JsonNode data(ResultActions r) throws Exception {
    return objectMapper.readTree(r.andReturn().getResponse().getContentAsString()).path("data");
  }

  private List<String> keys(JsonNode node) {
    List<String> keys = new ArrayList<>();
    node.fieldNames().forEachRemaining(keys::add);
    return keys;
  }

  private List<Long> ids(JsonNode array) {
    List<Long> ids = new ArrayList<>();
    array.forEach(item -> ids.add(item.path("commentId").asLong()));
    return ids;
  }

  private int commentCount(long postId) {
    return jdbc.queryForObject(
        "SELECT COUNT(*) FROM comment WHERE post_id = ?", Integer.class, postId);
  }

  // 1
  @Test
  void 로그인_없이_댓글을_보면_답글이_묶이고_다른_글의_댓글은_없으며_키와_author_키가_정해진_대로다() throws Exception {
    // Given 글 7: 댓글 11(답글 21·22), 댓글 12(답글 없음). 글 8: 댓글 31
    insertComment(11, POST_ID, null, 1, "첫 댓글", "2026-12-03 10:00:00");
    insertComment(12, POST_ID, null, 3, "둘째 댓글", "2026-12-03 10:01:00");
    insertComment(21, POST_ID, 11L, 3, "첫 답글", "2026-12-03 10:02:00");
    insertComment(22, POST_ID, 11L, 2, "둘째 답글", "2026-12-03 10:03:00");
    insertComment(31, OTHER_POST_ID, null, 2, "다른 글 댓글", "2026-12-03 10:04:00");

    // When
    ResultActions result = list("7", null);
    String body = result.andReturn().getResponse().getContentAsString();

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true));
    JsonNode items = data(result).path("items");
    assertThat(ids(items)).containsExactly(11L, 12L);
    assertThat(ids(items.get(0).path("replies"))).containsExactly(21L, 22L);
    assertThat(items.get(1).path("replies").isArray()).isTrue();
    assertThat(items.get(1).path("replies")).isEmpty();
    assertThat(keys(items.get(0)))
        .containsExactlyInAnyOrder(
            "commentId",
            "parentId",
            "content",
            "author",
            "mine",
            "deleted",
            "createdAt",
            "updatedAt",
            "replies");
    assertThat(keys(items.get(0).path("replies").get(0)))
        .containsExactlyInAnyOrder(
            "commentId",
            "parentId",
            "content",
            "author",
            "mine",
            "deleted",
            "createdAt",
            "updatedAt");
    assertThat(items.get(0).path("parentId").isNull()).isTrue();
    assertThat(items.get(0).path("deleted").asBoolean(true)).isFalse();
    assertThat(items.get(0).path("replies").get(0).path("parentId").asLong()).isEqualTo(11L);
    assertThat(keys(items.get(0).path("author")))
        .containsExactlyInAnyOrder("companyId", "companyName", "withdrawn");
    assertThat(body).doesNotContain("다른 글 댓글");
    assertThat(body)
        .doesNotContain(WRITER_NAME)
        .doesNotContain(WRITER_EMAIL)
        .doesNotContain("박둘째")
        .doesNotContain("other@member.test")
        .doesNotContain("최셋째")
        .doesNotContain("third@member.test");
  }

  // 2
  @Test
  void 오래된_것부터_같은_초면_번호가_작은_것이_먼저이고_고쳐도_순서가_그대로이며_두_SQL에_정렬이_있다() throws Exception {
    // Given 가장 먼저 쓴 댓글 13·답글 23이 가장 늦게 고쳐졌다. 11·12(21·22)는 같은 초
    insertComment(13, POST_ID, null, 1, "가장 먼저", "2026-12-03 09:00:00", "2026-12-04 09:59:00");
    insertComment(12, POST_ID, null, 1, "같은 초 큰 번호", T);
    insertComment(11, POST_ID, null, 1, "같은 초 작은 번호", T);
    insertComment(23, POST_ID, 13L, 1, "가장 먼저 답글", "2026-12-03 09:01:00", "2026-12-04 09:59:00");
    insertComment(22, POST_ID, 13L, 2, "같은 초 큰 번호 답글", T);
    insertComment(21, POST_ID, 13L, 2, "같은 초 작은 번호 답글", T);

    // When
    JsonNode items = data(list("7", null).andExpect(status().isOk())).path("items");

    // Then
    assertThat(ids(items)).containsExactly(13L, 11L, 12L);
    assertThat(ids(items.get(0).path("replies"))).containsExactly(23L, 21L, 22L);
    String orderBy =
        "(?is).*ORDER\\s+BY\\s+(\\w+\\.)?created_at(\\s+ASC)?\\s*,\\s*(\\w+\\.)?id(\\s+ASC)?.*";
    String topSql = boundSql("findTopLevel", Map.of("postId", POST_ID));
    String replySql = boundSql("findReplies", Map.of("parentIds", List.of(13L)));
    assertThat(topSql).matches(orderBy);
    assertThat(replySql).matches(orderBy);
  }

  private String boundSql(String statement, Map<String, Object> params) {
    return sqlSession
        .getConfiguration()
        .getMappedStatement(CommentMapper.class.getName() + "." + statement)
        .getBoundSql(params)
        .getSql();
  }

  // 3
  @Test
  void mine은_쓴_회원이_볼_때만_true이고_답글도_같으며_같은_회사의_다른_회원은_false다() throws Exception {
    // Given 회원 1이 쓴 댓글 11과 답글 21, 회원 3이 쓴 답글 22
    insertComment(11, POST_ID, null, 1, "내 댓글", "2026-12-03 10:00:00");
    insertComment(21, POST_ID, 11L, 1, "내 답글", "2026-12-03 10:01:00");
    insertComment(22, POST_ID, 11L, 3, "남의 답글", "2026-12-03 10:02:00");

    // When
    JsonNode asWriter = data(list("7", access(1, 10)).andExpect(status().isOk())).path("items");
    JsonNode asColleague = data(list("7", access(2, 10)).andExpect(status().isOk())).path("items");

    // Then
    assertThat(asWriter.get(0).path("mine").asBoolean()).isTrue();
    assertThat(asWriter.get(0).path("replies").get(0).path("mine").asBoolean()).isTrue();
    assertThat(asWriter.get(0).path("replies").get(1).path("mine").asBoolean(true)).isFalse();
    assertThat(asColleague.get(0).path("mine").asBoolean(true)).isFalse();
    assertThat(asColleague.get(0).path("replies").get(0).path("mine").asBoolean(true)).isFalse();
    assertThat(asColleague.get(0).path("replies").get(1).path("mine").asBoolean(true)).isFalse();
  }

  // 4
  @Test
  void 회사명을_바꾸면_새_이름이_보이고_탈퇴하면_회사_정보가_null에_withdrawn_true이며_내용은_그대로다() throws Exception {
    // Given
    insertComment(11, POST_ID, null, 1, "첫 댓글", "2026-12-03 10:00:00");
    insertComment(21, POST_ID, 11L, 1, "첫 답글", "2026-12-03 10:01:00");
    jdbc.update("UPDATE company SET name = '새이름산업' WHERE id = 10");

    // When / Then 회사명 변경
    JsonNode renamed = data(list("7", null).andExpect(status().isOk())).path("items").get(0);
    assertThat(renamed.path("author").path("companyName").asText()).isEqualTo("새이름산업");
    assertThat(renamed.path("author").path("companyId").asLong()).isEqualTo(10L);
    assertThat(renamed.path("author").path("withdrawn").asBoolean(true)).isFalse();

    // Given 탈퇴
    jdbc.update("UPDATE member SET status = 'INACTIVE' WHERE id = 1");

    // When / Then
    JsonNode gone = data(list("7", null).andExpect(status().isOk())).path("items").get(0);
    for (JsonNode node : new JsonNode[] {gone, gone.path("replies").get(0)}) {
      assertThat(node.path("author").has("companyId")).isTrue();
      assertThat(node.path("author").path("companyId").isNull()).isTrue();
      assertThat(node.path("author").has("companyName")).isTrue();
      assertThat(node.path("author").path("companyName").isNull()).isTrue();
      assertThat(node.path("author").path("withdrawn").asBoolean()).isTrue();
    }
    assertThat(gone.path("content").asText()).isEqualTo("첫 댓글");
    assertThat(gone.path("replies").get(0).path("content").asText()).isEqualTo("첫 답글");
  }

  // 5
  @Test
  void 본문의_script_줄바꿈_앞뒤_공백_이모지가_그대로이고_시각은_초_미만_없이_KST_오프셋이_붙는다() throws Exception {
    // Given
    String content = "  <script>alert(1)</script>\r\n둘째 줄 😀  ";
    insertComment(11, POST_ID, null, 1, content, "2026-12-03 10:00:00", "2026-12-03 11:30:15");

    // When
    ResultActions result = list("7", null);

    // Then
    result.andExpect(status().isOk());
    JsonNode item = data(result).path("items").get(0);
    assertThat(item.path("content").asText()).isEqualTo(content);
    assertThat(item.path("createdAt").asText()).isEqualTo("2026-12-03T10:00:00+09:00");
    assertThat(item.path("updatedAt").asText()).isEqualTo("2026-12-03T11:30:15+09:00");
  }

  // 6
  @Test
  void 댓글이_없는_글은_200에_빈_items이고_없는_글은_404이며_숫자가_아닌_번호는_400이다() throws Exception {
    // When / Then 댓글 없는 글
    ResultActions empty = list("7", null);
    empty.andExpect(status().isOk());
    assertThat(data(empty).path("items").isArray()).isTrue();
    assertThat(data(empty).path("items")).isEmpty();

    // When / Then 없는 글
    list("999", null)
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("POST_NOT_FOUND"));

    // When / Then 숫자가 아닌 번호
    list("abc", null)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }

  // 7
  @Test
  void 만료되거나_잘못된_Access는_401이고_탈퇴한_회원의_남은_Access는_200에_mine이_false다() throws Exception {
    // Given 회원 1이 쓴 댓글, 어제 발급해 만료된 Access
    insertComment(11, POST_ID, null, 1, "내 댓글", "2026-12-03 10:00:00");
    Clock past = Clock.fixed(Instant.parse("2026-12-03T00:30:00Z"), KST);
    String expired = new AccessTokenProvider(secret, past).issue(1L, 10L, "OWNER").token();

    // When / Then
    list("7", expired)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    list("7", "not.a.token").andExpect(status().isUnauthorized());

    // Given 쓴 회원이 탈퇴
    jdbc.update("UPDATE member SET status = 'INACTIVE' WHERE id = 1");

    // When / Then
    ResultActions result = list("7", access(1, 10));
    result.andExpect(status().isOk());
    assertThat(data(result).path("items").get(0).path("mine").asBoolean(true)).isFalse();
  }

  // 8
  @Test
  void 글을_지우면_그_글의_댓글과_답글_행이_모두_없어지고_다른_글의_댓글은_그대로다() throws Exception {
    // Given
    insertComment(11, POST_ID, null, 1, "첫 댓글", "2026-12-03 10:00:00");
    insertComment(21, POST_ID, 11L, 2, "첫 답글", "2026-12-03 10:01:00");
    insertComment(31, OTHER_POST_ID, null, 2, "다른 글 댓글", "2026-12-03 10:02:00");

    // When 글쓴이(회원 1)가 글 7을 지운다
    mockMvc
        .perform(delete("/api/posts/7").header("Authorization", "Bearer " + access(1, 10)))
        .andExpect(status().is2xxSuccessful());

    // Then
    assertThat(commentCount(POST_ID)).isZero();
    assertThat(commentCount(OTHER_POST_ID)).isEqualTo(1);
  }

  // 9 (회귀 보호)
  @Test
  void 로그인_없이_댓글_주소에_POST하면_401이다() throws Exception {
    // When / Then
    mockMvc
        .perform(
            post("/api/posts/7/comments").contentType(MediaType.APPLICATION_JSON).content("{}"))
        .andExpect(status().isUnauthorized());
  }
}
