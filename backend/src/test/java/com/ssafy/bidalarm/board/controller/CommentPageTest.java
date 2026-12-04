package com.ssafy.bidalarm.board.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * FR-BOARD-04.2 댓글 목록의 쪽 나누기·댓글 수·삭제된 자리. 댓글과 deleted_at은 SQL로 넣는다. H2 + 고정 시계(KST 2026-12-04
 * 10:00).
 */
@SpringBootTest
@AutoConfigureMockMvc
class CommentPageTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final long POST_ID = 7;
  private static final long OTHER_POST_ID = 8;
  private static final String T = "2026-12-03 10:00:00";
  private static final String DELETED_AT = "2026-12-03 12:00:00";
  private static final String DELETED_CONTENT = "지운본문비밀문장";
  private static final String DELETER_COMPANY = "지운이사랑상사";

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

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    jdbc.update("INSERT INTO company (id, name) VALUES (20, '라마바설비')");
    jdbc.update("INSERT INTO company (id, name) VALUES (30, '" + DELETER_COMPANY + "')");
    insertMember(1, 10, "hong@writer.test", "홍길동", "ACTIVE");
    insertMember(2, 10, "other@member.test", "박둘째", "ACTIVE");
    insertMember(3, 20, "third@member.test", "최셋째", "ACTIVE");
    insertMember(4, 30, "deleter@member.test", "지운이", "ACTIVE");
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

  private void insertMember(long id, long companyId, String email, String name, String status) {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (?, ?, ?, 'x', ?, 'OWNER', ?)",
        id,
        companyId,
        email,
        name,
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
      long id, long postId, Long parentId, long memberId, String createdAt, String deletedAt) {
    jdbc.update(
        "INSERT INTO comment (id, post_id, parent_id, member_id, content, deleted_at, created_at,"
            + " updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
        id,
        postId,
        parentId,
        memberId,
        deletedAt == null ? "댓글 " + id : DELETED_CONTENT + id,
        deletedAt,
        createdAt,
        createdAt);
  }

  private void insertComment(long id, long postId, Long parentId, long memberId, String createdAt) {
    insertComment(id, postId, parentId, memberId, createdAt, null);
  }

  private void insertDeleted(long id, Long parentId, long memberId, String createdAt) {
    insertComment(id, POST_ID, parentId, memberId, createdAt, DELETED_AT);
  }

  private String second(int offsetSeconds) {
    return String.format("2026-12-03 10:%02d:%02d", offsetSeconds / 60, offsetSeconds % 60);
  }

  /** 글 7에 최상위 댓글 id 1..count를 1초씩 띄워 넣는다. */
  private void insertTopLevels(int count) {
    for (int i = 1; i <= count; i++) {
      insertComment(i, POST_ID, null, 1, second(i));
    }
  }

  private ResultActions list(String postId, String query, String accessToken) throws Exception {
    var request = get("/api/posts/" + postId + "/comments" + query);
    if (accessToken != null) {
      request.header("Authorization", "Bearer " + accessToken);
    }
    return mockMvc.perform(request);
  }

  private ResultActions list(String query) throws Exception {
    return list("7", query, null);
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

  private int replyTotal(JsonNode items) {
    int total = 0;
    for (JsonNode item : items) {
      total += item.path("replies").size();
    }
    return total;
  }

  // 1
  @Test
  void 댓글이_없는_글은_data의_키_5개와_page_1_size_20_두_수_0_빈_items다() throws Exception {
    // When
    ResultActions result = list("");

    // Then
    result.andExpect(status().isOk());
    JsonNode data = data(result);
    assertThat(keys(data))
        .containsExactlyInAnyOrder("items", "page", "size", "totalCount", "commentCount");
    assertThat(data.path("page").asInt()).isEqualTo(1);
    assertThat(data.path("size").asInt()).isEqualTo(20);
    assertThat(data.path("totalCount").asInt(-1)).isZero();
    assertThat(data.path("commentCount").asInt(-1)).isZero();
    assertThat(data.path("items").isArray()).isTrue();
    assertThat(data.path("items")).isEmpty();
  }

  // 2
  @Test
  void 댓글_21개는_20개씩_나뉘고_없는_쪽은_빈_목록이며_두_수는_모든_쪽에서_같다() throws Exception {
    // Given 최상위 21개, 1쪽의 첫 댓글(1)에 답글 9개 (101~109)
    insertTopLevels(21);
    for (int i = 1; i <= 9; i++) {
      insertComment(100 + i, POST_ID, 1L, 2, second(100 + i));
    }

    // When
    JsonNode page1 = data(list("?page=1").andExpect(status().isOk()));
    JsonNode page2 = data(list("?page=2").andExpect(status().isOk()));
    JsonNode page3 = data(list("?page=3").andExpect(status().isOk()));
    JsonNode huge = data(list("?page=2147483647").andExpect(status().isOk()));

    // Then
    assertThat(page1.path("items")).hasSize(20);
    assertThat(replyTotal(page1.path("items"))).isEqualTo(9);
    assertThat(page2.path("items")).hasSize(1);
    assertThat(replyTotal(page2.path("items"))).isZero();
    assertThat(page3.path("items").isArray()).isTrue();
    assertThat(page3.path("items")).isEmpty();
    assertThat(huge.path("items").isArray()).isTrue();
    assertThat(huge.path("items")).isEmpty();
    for (JsonNode data : List.of(page1, page2, page3, huge)) {
      assertThat(data.path("totalCount").asInt()).isEqualTo(21);
      assertThat(data.path("commentCount").asInt()).isEqualTo(30);
    }
  }

  // 3
  @Test
  void page가_0_음수_숫자아님_int초과면_400이고_빈_값은_1쪽이며_size를_보내도_20개다() throws Exception {
    // Given
    insertTopLevels(21);

    // When / Then 400
    list("?page=0").andExpect(status().isBadRequest());
    list("?page=-1").andExpect(status().isBadRequest());
    list("?page=abc").andExpect(status().isBadRequest());
    list("?page=2147483648").andExpect(status().isBadRequest());
    // 없는 글이어도 page가 틀리면 400이 먼저다
    list("999", "?page=0", null).andExpect(status().isBadRequest());

    // When / Then 빈 값은 1쪽
    JsonNode empty = data(list("?page=").andExpect(status().isOk()));
    assertThat(empty.path("page").asInt()).isEqualTo(1);
    assertThat(empty.path("items")).hasSize(20);

    // When / Then size는 무시
    JsonNode sized = data(list("?size=1").andExpect(status().isOk()));
    assertThat(sized.path("items")).hasSize(20);
    assertThat(sized.path("size").asInt()).isEqualTo(20);
  }

  // 4
  @Test
  void 답글이_남은_지운_댓글은_자리로_보이고_키는_그대로이며_지운_본문과_회사명은_응답에_없다() throws Exception {
    // Given 회원 4(지운이사랑상사)가 쓴 댓글 11을 지웠고, 살아 있는 답글 21이 있다. DB에는 본문이 남아 있다
    insertDeleted(11, null, 4, second(1));
    insertComment(21, POST_ID, 11L, 2, second(2));

    // When 쓴 회원이 본다
    ResultActions result = list("7", "", access(4, 30));
    String body = result.andReturn().getResponse().getContentAsString();

    // Then
    result.andExpect(status().isOk());
    JsonNode items = data(result).path("items");
    assertThat(ids(items)).containsExactly(11L);
    JsonNode place = items.get(0);
    assertThat(keys(place))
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
    assertThat(place.path("deleted").asBoolean(false)).isTrue();
    assertThat(place.path("mine").asBoolean(true)).isFalse();
    for (String key : List.of("content", "author", "createdAt", "updatedAt")) {
      assertThat(place.has(key)).as(key + " 키가 있다").isTrue();
      assertThat(place.path(key).isNull()).as(key + "가 null이다").isTrue();
    }
    assertThat(ids(place.path("replies"))).containsExactly(21L);
    assertThat(place.path("replies").get(0).path("content").asText()).isEqualTo("댓글 21");
    assertThat(body).doesNotContain(DELETED_CONTENT).doesNotContain(DELETER_COMPANY);
  }

  // 5
  @Test
  void 답글이_없거나_모두_지워진_지운_댓글은_사라지고_일부만_지워졌으면_자리와_남은_답글만_나온다() throws Exception {
    // Given 11: 답글이 처음부터 없음. 12: 답글 22·23이 모두 지워짐. 13: 답글 24 지움, 25 남음
    insertDeleted(11, null, 1, second(1));
    insertDeleted(12, null, 1, second(2));
    insertDeleted(22, 12L, 2, second(22));
    insertDeleted(23, 12L, 2, second(23));
    insertDeleted(13, null, 1, second(3));
    insertDeleted(24, 13L, 2, second(24));
    insertComment(25, POST_ID, 13L, 2, second(25));

    // When
    JsonNode items = data(list("").andExpect(status().isOk())).path("items");

    // Then
    assertThat(ids(items)).containsExactly(13L);
    assertThat(items.get(0).path("deleted").asBoolean(false)).isTrue();
    assertThat(ids(items.get(0).path("replies"))).containsExactly(25L);
  }

  // 6
  @Test
  void totalCount는_삭제된_자리를_세고_commentCount는_자리를_빼고_남은_답글과_탈퇴한_회원의_댓글을_센다() throws Exception {
    // Given 글 7
    insertDeleted(11, null, 1, second(1)); // 사라짐 (답글 없음)
    insertDeleted(12, null, 1, second(2)); // 자리 (답글 22 남음)
    insertComment(22, POST_ID, 12L, 3, second(22)); // 보임
    insertDeleted(23, 12L, 3, second(23)); // 지운 답글
    insertDeleted(13, null, 1, second(3)); // 사라짐 (답글 24 지움)
    insertDeleted(24, 13L, 3, second(24));
    insertComment(14, POST_ID, null, 1, second(4)); // 일반 댓글
    insertComment(15, POST_ID, null, 2, second(5)); // 탈퇴한 회원(2)의 댓글
    insertComment(25, POST_ID, 15L, 1, second(25)); // 보임
    insertDeleted(26, 15L, 1, second(26)); // 지운 답글
    jdbc.update("UPDATE member SET status = 'INACTIVE' WHERE id = 2");
    // 다른 글의 댓글과 답글
    insertComment(31, OTHER_POST_ID, null, 3, second(31));
    insertComment(33, OTHER_POST_ID, 31L, 3, second(33));

    // When
    JsonNode data = data(list("").andExpect(status().isOk()));

    // Then
    // totalCount: 보이는 최상위 줄 = 자리 12, 일반 14, 탈퇴 회원 15 = 3 (사라진 11·13, 다른 글 31은 안 셈)
    assertThat(data.path("totalCount").asInt()).isEqualTo(3);
    // commentCount: 지우지 않은 것 = 14, 15, 22, 25 = 4 (자리 12, 지운 11·13·23·24·26, 다른 글 31·33은 안 셈)
    assertThat(data.path("commentCount").asInt()).isEqualTo(4);
  }

  // 7
  @Test
  void 같은_초의_20_21번째_댓글은_번호가_작은_것이_1쪽이고_겹치거나_빠지지_않으며_SQL에_id_정렬과_LIMIT이_있다() throws Exception {
    // Given 사라질 댓글(답글 없는 지운 최상위) 2개를 앞에 둔다
    insertDeleted(1, null, 1, "2026-12-03 08:00:00");
    insertDeleted(2, null, 1, "2026-12-03 08:00:01");
    // 보이는 댓글 21개: 101~119는 서로 다른 초
    for (int i = 1; i <= 19; i++) {
      insertComment(100 + i, POST_ID, null, 1, second(i));
    }
    // 20·21번째는 같은 초이고 번호가 큰 것(121)을 먼저 넣는다
    insertComment(121, POST_ID, null, 1, "2026-12-03 10:30:00");
    insertComment(120, POST_ID, null, 1, "2026-12-03 10:30:00");

    // When
    JsonNode page1 = data(list("?page=1").andExpect(status().isOk())).path("items");
    JsonNode page2 = data(list("?page=2").andExpect(status().isOk())).path("items");

    // Then
    assertThat(page1).hasSize(20);
    assertThat(ids(page1)).contains(120L).doesNotContain(121L);
    assertThat(ids(page2)).containsExactly(121L);
    List<Long> all = new ArrayList<>(ids(page1));
    all.addAll(ids(page2));
    assertThat(all).doesNotHaveDuplicates().hasSize(21).doesNotContain(1L, 2L);
    String sql = boundSql("findTopLevel", Map.of("postId", POST_ID, "limit", 20, "offset", 0));
    assertThat(sql)
        .matches(
            "(?is).*ORDER\\s+BY\\s+(\\w+\\.)?created_at(\\s+ASC)?\\s*,\\s*(\\w+\\.)?id(\\s+ASC)?"
                + "\\s+LIMIT\\b.*");
  }

  private String access(long memberId, long companyId) {
    return accessTokenProvider.issue(memberId, companyId, "OWNER").token();
  }

  private String boundSql(String statement, Map<String, Object> params) {
    return sqlSession
        .getConfiguration()
        .getMappedStatement(CommentMapper.class.getName() + "." + statement)
        .getBoundSql(params)
        .getSql();
  }
}
