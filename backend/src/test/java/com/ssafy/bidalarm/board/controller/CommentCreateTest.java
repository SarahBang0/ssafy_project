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
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.ssafy.bidalarm.board.dto.PostRow;
import com.ssafy.bidalarm.board.mapper.PostMapper;
import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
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

/**
 * FR-BOARD-04.3 댓글 쓰기 POST /api/posts/{postId}/comments. H2 + 고정 시계(KST 2026-12-04 12:00:00.700).
 */
@SpringBootTest
@AutoConfigureMockMvc
class CommentCreateTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final long POST_ID = 7;
  private static final long MISSING = 9999;
  private static final String LONG_MSG = "댓글은 500자까지 쓸 수 있어요";
  private static final String EMPTY_MSG = "댓글을 입력해 주세요";
  private static final String POST_NOT_FOUND_MSG = "글을 찾을 수 없어요";
  private static final String EMOJI = "😀";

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

  // 8번에서만 stub한다. 테스트가 끝나면 Spring이 stub을 되돌린다.
  @MockitoSpyBean PostMapper postMapper;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    jdbc.update("INSERT INTO company (id, name) VALUES (20, '라마바설비')");
    insertMember(1, 10, "owner@member.test", "홍길동", "OWNER", "ACTIVE");
    insertMember(2, 10, "member@member.test", "박둘째", "MEMBER", "ACTIVE");
    insertMember(3, 20, "third@member.test", "최셋째", "OWNER", "ACTIVE");
    insertMember(4, 10, "gone@member.test", "김탈퇴", "OWNER", "INACTIVE");
    // 글 7은 다른 회사의 대표(3)가 쓴 글이다
    jdbc.update(
        "INSERT INTO post (id, member_id, category, title, content, created_at, updated_at)"
            + " VALUES (?, 3, 'QUESTION', '지역 제한 질문', '본문입니다', '2026-12-03 10:00:00',"
            + " '2026-12-03 10:00:00')",
        POST_ID);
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

  private String access(long memberId, long companyId, String role) {
    return accessTokenProvider.issue(memberId, companyId, role).token();
  }

  private Map<String, Object> body(Object content) {
    Map<String, Object> map = new LinkedHashMap<>();
    map.put("content", content);
    return map;
  }

  private ResultActions write(String postId, Map<String, Object> body, String accessToken)
      throws Exception {
    return writeRaw(postId, objectMapper.writeValueAsString(body), accessToken);
  }

  private ResultActions write(Map<String, Object> body, String accessToken) throws Exception {
    return write(String.valueOf(POST_ID), body, accessToken);
  }

  private ResultActions writeRaw(String postId, String json, String accessToken) throws Exception {
    var request =
        post("/api/posts/" + postId + "/comments").contentType(MediaType.APPLICATION_JSON);
    if (json != null) {
      request.content(json);
    }
    if (accessToken != null) {
      request.header("Authorization", "Bearer " + accessToken);
    }
    return mockMvc.perform(request);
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

  private int commentCount() {
    return jdbc.queryForObject("SELECT COUNT(*) FROM comment", Integer.class);
  }

  private String dbContent(long commentId) {
    return jdbc.queryForObject("SELECT content FROM comment WHERE id = ?", String.class, commentId);
  }

  private LocalDateTime dbTime(String column, long commentId) {
    Timestamp t =
        jdbc.queryForObject(
            "SELECT " + column + " FROM comment WHERE id = ?", Timestamp.class, commentId);
    return t.toLocalDateTime();
  }

  private void expectError(ResultActions result, int status, String code, String message)
      throws Exception {
    result
        .andExpect(status().is(status))
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value(code))
        .andExpect(jsonPath("$.error.message").value(message));
  }

  private void expectInvalid(Object content, String message) throws Exception {
    expectError(write(body(content), access(1, 10, "OWNER")), 400, "INVALID_INPUT", message);
    assertThat(commentCount()).isZero();
  }

  /** 201을 확인하고 응답의 commentId를 돌려준다. */
  private long expectCreated(Object content) throws Exception {
    ResultActions result = write(body(content), access(1, 10, "OWNER"));
    result.andExpect(status().isCreated());
    return data(result).path("commentId").asLong();
  }

  // 1
  @Test
  void 대표와_구성원이_남의_글에_댓글을_쓰면_201과_키_8개이고_목록에서도_같은_값이다() throws Exception {
    // Given 글쓴이(3, 다른 회사)와 다른 회사의 대표(1)·구성원(2)
    long[] writers = {1, 2};
    String[] roles = {"OWNER", "MEMBER"};
    for (int i = 0; i < writers.length; i++) {
      long memberId = writers[i];
      String token = access(memberId, 10, roles[i]);
      String content = "댓글 " + memberId;

      // When
      ResultActions result = write(body(content), token);

      // Then
      result
          .andExpect(status().isCreated())
          .andExpect(jsonPath("$.success").value(true))
          .andExpect(jsonPath("$.data.parentId").value((Object) null))
          .andExpect(jsonPath("$.data.content").value(content))
          .andExpect(jsonPath("$.data.author.companyId").value(10))
          .andExpect(jsonPath("$.data.author.companyName").value("가나다건설"))
          .andExpect(jsonPath("$.data.author.withdrawn").value(false))
          .andExpect(jsonPath("$.data.mine").value(true))
          .andExpect(jsonPath("$.data.deleted").value(false));
      JsonNode created = data(result);
      assertThat(keys(created))
          .containsExactlyInAnyOrder(
              "commentId",
              "parentId",
              "content",
              "author",
              "mine",
              "deleted",
              "createdAt",
              "updatedAt");
      JsonNode listed = null;
      for (JsonNode item : data(list(token).andExpect(status().isOk())).path("items")) {
        if (item.path("commentId").asLong() == created.path("commentId").asLong()) {
          listed = item;
        }
      }
      assertThat(listed).as("목록에 새 댓글이 있다").isNotNull();
      ObjectNode listedCopy = listed.deepCopy();
      listedCopy.remove("replies");
      assertThat(listedCopy).isEqualTo(created);
    }
  }

  // 2
  @Test
  void 댓글은_500자와_이모지_500개까지_통과하고_응답과_DB에_그대로_있다() throws Exception {
    // Given
    String[] contents = {"가".repeat(500), EMOJI.repeat(500)};

    for (String content : contents) {
      // When
      ResultActions result = write(body(content), access(1, 10, "OWNER"));

      // Then
      result.andExpect(status().isCreated());
      JsonNode created = data(result);
      assertThat(created.path("content").asText()).isEqualTo(content);
      assertThat(dbContent(created.path("commentId").asLong())).isEqualTo(content);
    }
  }

  // 3
  @Test
  void 댓글이_501자면_길이_문구이고_비었거나_공백_줄바꿈뿐이면_입력_문구이며_댓글은_늘지_않는다() throws Exception {
    // Given / When / Then 길이
    expectInvalid("가".repeat(501), LONG_MSG);
    expectInvalid(EMOJI.repeat(501), LONG_MSG);
    // 내용 없음: 키 없음, null, 빈 값, 공백(전각·탭)·줄바꿈뿐
    expectError(
        writeRaw(String.valueOf(POST_ID), "{}", access(1, 10, "OWNER")),
        400,
        "INVALID_INPUT",
        EMPTY_MSG);
    expectInvalid(null, EMPTY_MSG);
    expectInvalid("", EMPTY_MSG);
    expectInvalid("　", EMPTY_MSG);
    expectInvalid("\t", EMPTY_MSG);
    expectInvalid(" 　\t\r\n ", EMPTY_MSG);
    assertThat(commentCount()).isZero();
  }

  // 4
  @Test
  void 앞뒤_공백_줄바꿈_script_엔티티는_바뀌지_않고_DB에_들어간다() throws Exception {
    // Given
    String[] contents = {"  앞뒤 공백  ", "첫 줄\r\n둘째 줄", "<script>alert(1)</script>", "&lt;b&gt;"};

    for (String content : contents) {
      // When
      long commentId = expectCreated(content);

      // Then
      assertThat(dbContent(commentId)).isEqualTo(content);
    }
  }

  // 5
  @Test
  void 요청에_섞인_memberId_commentId_createdAt_author는_무시하고_로그인한_회원의_새_댓글이_된다() throws Exception {
    // Given 다른 회원(3)이 쓴 댓글 5가 이미 있다
    jdbc.update(
        "INSERT INTO comment (id, post_id, parent_id, member_id, content, created_at, updated_at)"
            + " VALUES (5, ?, NULL, 3, '남의 댓글', '2026-12-03 10:00:00', '2026-12-03 11:30:15')",
        POST_ID);
    Map<String, Object> request = body("내 댓글");
    request.put("memberId", 3);
    request.put("commentId", 5);
    request.put("createdAt", "2020-01-01T00:00:00+09:00");
    Map<String, Object> fakeAuthor = new LinkedHashMap<>();
    fakeAuthor.put("companyId", 20);
    fakeAuthor.put("companyName", "가짜회사");
    fakeAuthor.put("withdrawn", true);
    request.put("author", fakeAuthor);

    // When 회원 1이 쓴다
    ResultActions result = write(request, access(1, 10, "OWNER"));

    // Then
    result
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.data.author.companyId").value(10))
        .andExpect(jsonPath("$.data.author.companyName").value("가나다건설"))
        .andExpect(jsonPath("$.data.author.withdrawn").value(false))
        .andExpect(jsonPath("$.data.mine").value(true));
    long newId = data(result).path("commentId").asLong();
    assertThat(newId).isNotEqualTo(5L);
    assertThat(jdbc.queryForObject("SELECT member_id FROM comment WHERE id = ?", Long.class, newId))
        .isEqualTo(1L);
    assertThat(dbTime("created_at", newId)).isEqualTo(LocalDateTime.of(2026, 12, 4, 12, 0, 0));
    assertThat(commentCount()).isEqualTo(2);
    Map<String, Object> old = jdbc.queryForMap("SELECT * FROM comment WHERE id = 5");
    assertThat(old.get("MEMBER_ID")).isEqualTo(3L);
    assertThat(old.get("CONTENT")).isEqualTo("남의 댓글");
    assertThat(dbTime("created_at", 5)).isEqualTo(LocalDateTime.of(2026, 12, 3, 10, 0, 0));
    assertThat(dbTime("updated_at", 5)).isEqualTo(LocalDateTime.of(2026, 12, 3, 11, 30, 15));
  }

  // 6
  @Test
  void 열두시_정각_0_7초에_쓰면_응답과_DB의_두_시각이_모두_열두시_정각이다() throws Exception {
    // Given 고정 시계 2026-12-04 12:00:00.700

    // When
    ResultActions result = write(body("댓글"), access(1, 10, "OWNER"));

    // Then
    result
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.data.createdAt").value("2026-12-04T12:00:00+09:00"))
        .andExpect(jsonPath("$.data.updatedAt").value("2026-12-04T12:00:00+09:00"));
    long commentId = data(result).path("commentId").asLong();
    LocalDateTime noon = LocalDateTime.of(2026, 12, 4, 12, 0, 0);
    assertThat(dbTime("created_at", commentId)).isEqualTo(noon);
    assertThat(dbTime("updated_at", commentId)).isEqualTo(noon);
  }

  // 7
  @Test
  void 없는_글은_404_로그인_없음과_탈퇴한_회원은_401_글_번호_글자와_본문_없음_깨진_JSON은_400이고_댓글은_늘지_않는다() throws Exception {
    String owner = access(1, 10, "OWNER");
    String gone = access(4, 10, "OWNER");

    // Given / When / Then 없는 글에 틀린 입력 → 입력 400이 아니라 404
    expectError(
        write(String.valueOf(MISSING), body(""), owner), 404, "POST_NOT_FOUND", POST_NOT_FOUND_MSG);
    // 로그인 안 함 (회귀 보호)
    write(body("댓글"), null).andExpect(status().isUnauthorized());
    // 탈퇴한 회원의 남은 Access + 없는 글 → 404가 아니라 401
    write(String.valueOf(MISSING), body("댓글"), gone)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    // 글 번호가 글자
    writeRaw("abc", "{\"content\":\"댓글\"}", owner)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
    // 요청 내용 없음, 깨진 JSON
    writeRaw(String.valueOf(POST_ID), null, owner)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
    writeRaw(String.valueOf(POST_ID), "{\"content\":", owner)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
    assertThat(commentCount()).isZero();
  }

  // 8
  @Test
  void 글을_확인한_직후_저장하기_전에_글이_지워지면_404이고_500이_아니며_댓글은_안_생긴다() throws Exception {
    // Given 서비스가 글을 확인(findById)한 직후, 댓글을 저장하기 전에 다른 연결로 글을 지운다
    AtomicInteger deleted = new AtomicInteger();
    doAnswer(
            invocation -> {
              // MyBatis 매퍼는 인터페이스라 callRealMethod()를 못 쓴다. 감싸지 않은 매퍼로 진짜를 부른다
              long postId = invocation.getArgument(0);
              PostRow found = sqlSession.getMapper(PostMapper.class).findById(postId);
              deleted.addAndGet(jdbc.update("DELETE FROM post WHERE id = ?", postId));
              return found;
            })
        .when(postMapper)
        .findById(anyLong());

    // When
    ResultActions result = write(body("댓글"), access(1, 10, "OWNER"));

    // Then
    assertThat(deleted.get()).as("글 지우기가 실행됐다").isEqualTo(1);
    expectError(result, 404, "POST_NOT_FOUND", POST_NOT_FOUND_MSG);
    assertThat(commentCount()).isZero();
  }
}
