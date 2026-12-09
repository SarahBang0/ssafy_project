package com.ssafy.bidalarm.board.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** FR-BOARD-01.2 글 쓰기 POST /api/posts. H2 + 고정 시계(KST 2026-12-04 12:00:00.700). */
@SpringBootTest
@AutoConfigureMockMvc
class PostCreateTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String CATEGORY_MSG = "카테고리를 골라 주세요";
  private static final String TITLE_LEN_MSG = "제목은 1~100자로 입력해 주세요";
  private static final String TITLE_LINE_MSG = "제목은 한 줄로 입력해 주세요";
  private static final String CONTENT_LONG_MSG = "내용은 2,000자까지 쓸 수 있어요";
  private static final String CONTENT_EMPTY_MSG = "내용을 입력해 주세요";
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
  @Autowired AccessTokenProvider accessTokenProvider;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    jdbc.update("INSERT INTO company (id, name) VALUES (20, '라마바설비')");
    insertMember(1, 10, "owner@member.test", "홍길동", "OWNER", "ACTIVE");
    insertMember(2, 10, "member@member.test", "박둘째", "MEMBER", "ACTIVE");
    insertMember(3, 20, "third@member.test", "최셋째", "OWNER", "ACTIVE");
    insertMember(4, 10, "gone@member.test", "김탈퇴", "OWNER", "INACTIVE");
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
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

  private Map<String, Object> body(Object category, Object title, Object content) {
    Map<String, Object> map = new LinkedHashMap<>();
    map.put("category", category);
    map.put("title", title);
    map.put("content", content);
    return map;
  }

  private ResultActions write(Map<String, Object> body, String accessToken) throws Exception {
    return writeRaw(objectMapper.writeValueAsString(body), accessToken);
  }

  private ResultActions writeRaw(String json, String accessToken) throws Exception {
    var request = post("/api/posts").contentType(MediaType.APPLICATION_JSON);
    if (json != null) {
      request.content(json);
    }
    if (accessToken != null) {
      request.header("Authorization", "Bearer " + accessToken);
    }
    return mockMvc.perform(request);
  }

  private ResultActions view(long postId, String accessToken) throws Exception {
    return mockMvc.perform(
        get("/api/posts/" + postId).header("Authorization", "Bearer " + accessToken));
  }

  private JsonNode data(ResultActions r) throws Exception {
    return objectMapper.readTree(r.andReturn().getResponse().getContentAsString()).path("data");
  }

  private List<String> keys(JsonNode node) {
    List<String> keys = new ArrayList<>();
    node.fieldNames().forEachRemaining(keys::add);
    return keys;
  }

  private int postCount() {
    return jdbc.queryForObject("SELECT COUNT(*) FROM post", Integer.class);
  }

  private String dbTitle(long postId) {
    return jdbc.queryForObject("SELECT title FROM post WHERE id = ?", String.class, postId);
  }

  private String dbContent(long postId) {
    return jdbc.queryForObject("SELECT content FROM post WHERE id = ?", String.class, postId);
  }

  private LocalDateTime dbTime(String column, long postId) {
    Timestamp t =
        jdbc.queryForObject(
            "SELECT " + column + " FROM post WHERE id = ?", Timestamp.class, postId);
    return t.toLocalDateTime();
  }

  private void expectInvalid(Map<String, Object> body, String message) throws Exception {
    write(body, access(1, 10, "OWNER"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"))
        .andExpect(jsonPath("$.error.message").value(message));
    assertThat(postCount()).isZero();
  }

  /** 201을 확인하고 응답의 postId를 돌려준다. */
  private long expectCreated(Map<String, Object> body) throws Exception {
    ResultActions result = write(body, access(1, 10, "OWNER"));
    result.andExpect(status().isCreated());
    return data(result).path("postId").asLong();
  }

  // 1
  @Test
  void 대표와_구성원이_글을_쓰면_201과_글_하나의_모양이고_돌려준_번호로_보면_같은_값이다() throws Exception {
    // Given 대표(1)와 MEMBER 역할의 구성원(2), 같은 회사
    long[][] writers = {{1, 10}, {2, 10}};
    String[] roles = {"OWNER", "MEMBER"};
    for (int i = 0; i < writers.length; i++) {
      long memberId = writers[i][0];
      String token = access(memberId, writers[i][1], roles[i]);
      String title = "제목 " + memberId;

      // When
      ResultActions result = write(body("QUESTION", title, "본문\n둘째 줄"), token);

      // Then
      result
          .andExpect(status().isCreated())
          .andExpect(jsonPath("$.success").value(true))
          .andExpect(jsonPath("$.data.category").value("QUESTION"))
          .andExpect(jsonPath("$.data.title").value(title))
          .andExpect(jsonPath("$.data.content").value("본문\n둘째 줄"))
          .andExpect(jsonPath("$.data.mine").value(true))
          .andExpect(jsonPath("$.data.author.companyId").value(10))
          .andExpect(jsonPath("$.data.author.companyName").value("가나다건설"))
          .andExpect(jsonPath("$.data.author.withdrawn").value(false));
      JsonNode created = data(result);
      assertThat(keys(created))
          .containsExactlyInAnyOrder(
              "postId",
              "category",
              "title",
              "content",
              "author",
              "mine",
              "createdAt",
              "updatedAt",
              "bid");
      assertThat(keys(created.path("author")))
          .containsExactlyInAnyOrder("companyId", "companyName", "withdrawn");
      long newId = jdbc.queryForObject("SELECT id FROM post WHERE title = ?", Long.class, title);
      assertThat(created.path("postId").asLong()).isEqualTo(newId);
      JsonNode viewed = data(view(newId, token).andExpect(status().isOk()));
      assertThat(viewed).isEqualTo(created);
    }
  }

  // 2
  @Test
  void 카테고리가_없거나_세_값이_아니면_400_카테고리를_골라_주세요다() throws Exception {
    // Given 키가 없는 JSON, null, 빈 값, 소문자, 한글, 뒤 공백
    Map<String, Object> noKey = new LinkedHashMap<>();
    noKey.put("title", "제목");
    noKey.put("content", "본문");
    expectInvalid(noKey, CATEGORY_MSG);

    // When / Then
    for (String category : new String[] {null, "", "free", "자유", "FREE "}) {
      expectInvalid(body(category, "제목", "본문"), CATEGORY_MSG);
    }
  }

  // 3
  @Test
  void 제목은_앞뒤_공백을_뺀_100자와_이모지_100개까지_통과하고_뺀_제목으로_저장된다() throws Exception {
    // 이모지 100개(UTF-16 200) 저장은 H2가 VARCHAR(100)을 UTF-16 길이로 세어 막으므로 로컬 MySQL에서 확인한다
    // (TDD 기록 「결과」). 본문을 비워 보내 본문 문구가 나오면 제목 검사는 통과한 것이다.
    expectInvalid(body("FREE", EMOJI.repeat(100), ""), CONTENT_EMPTY_MSG);

    // Given 입력 → 저장될 제목
    String hundred = "가".repeat(100);
    String[][] cases = {
      {"  공백 제목  ", "공백 제목"},
      {"　전각 제목　", "전각 제목"},
      {hundred, hundred},
      {"　 " + hundred + " 　", hundred},
    };

    for (String[] c : cases) {
      // When
      long postId = expectCreated(body("FREE", c[0], "본문"));

      // Then
      assertThat(dbTitle(postId)).isEqualTo(c[1]);
    }
  }

  // 4
  @Test
  void 제목이_101자이거나_비었거나_공백뿐이면_길이_문구이고_가운데_줄바꿈은_한_줄_문구다() throws Exception {
    // Given / When / Then 길이
    expectInvalid(body("FREE", "가".repeat(101), "본문"), TITLE_LEN_MSG);
    expectInvalid(body("FREE", null, "본문"), TITLE_LEN_MSG);
    expectInvalid(body("FREE", "", "본문"), TITLE_LEN_MSG);
    expectInvalid(body("FREE", "　　", "본문"), TITLE_LEN_MSG);
    // 가운데 줄바꿈
    expectInvalid(body("FREE", "첫 줄\n둘째 줄", "본문"), TITLE_LINE_MSG);
    expectInvalid(body("FREE", "첫 줄\r둘째 줄", "본문"), TITLE_LINE_MSG);
  }

  // 5
  @Test
  void 본문은_2000자와_이모지_2000개까지_통과하고_글자_그대로_저장된다() throws Exception {
    // Given
    String[] contents = {
      "가".repeat(2000),
      EMOJI.repeat(2000),
      "  앞뒤 공백  ",
      "첫 줄\r\n둘째 줄",
      "<script>alert(1)</script>",
      "&lt;b&gt;",
    };

    for (String content : contents) {
      // When
      long postId = expectCreated(body("FREE", "제목", content));

      // Then
      assertThat(dbContent(postId)).isEqualTo(content);
    }
  }

  // 6
  @Test
  void 본문이_2001자면_길이_문구이고_비었거나_공백_줄바꿈뿐이면_내용을_입력해_주세요다() throws Exception {
    // Given / When / Then
    expectInvalid(body("FREE", "제목", "가".repeat(2001)), CONTENT_LONG_MSG);
    expectInvalid(body("FREE", "제목", null), CONTENT_EMPTY_MSG);
    expectInvalid(body("FREE", "제목", ""), CONTENT_EMPTY_MSG);
    expectInvalid(body("FREE", "제목", " \n\r\n\t "), CONTENT_EMPTY_MSG);
  }

  // 7
  @Test
  void 여러_칸이_틀리면_카테고리_다음_제목_순서의_첫_문구만_주고_글은_늘지_않는다() throws Exception {
    // Given / When / Then 세 칸 모두 틀림 → 카테고리
    expectInvalid(body("free", "", ""), CATEGORY_MSG);
    // 카테고리만 맞음, 제목과 본문이 틀림 → 제목
    expectInvalid(body("FREE", "", ""), TITLE_LEN_MSG);
  }

  // 8
  @Test
  void 요청에_섞인_memberId_postId_createdAt_author는_무시하고_로그인한_회원의_새_글이_된다() throws Exception {
    // Given 다른 회원(3)이 쓴 글 7이 이미 있다
    jdbc.update(
        "INSERT INTO post (id, member_id, category, title, content, created_at, updated_at)"
            + " VALUES (7, 3, 'QUESTION', '남의 글', '남의 본문', '2026-12-03 10:00:00',"
            + " '2026-12-03 11:30:15')");
    Map<String, Object> request = body("FREE", "내 글", "내 본문");
    request.put("memberId", 3);
    request.put("postId", 7);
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
    long newId = data(result).path("postId").asLong();
    assertThat(newId).isNotEqualTo(7L);
    assertThat(jdbc.queryForObject("SELECT member_id FROM post WHERE id = ?", Long.class, newId))
        .isEqualTo(1L);
    assertThat(dbTime("created_at", newId)).isEqualTo(LocalDateTime.of(2026, 12, 4, 12, 0, 0));
    assertThat(postCount()).isEqualTo(2);
    Map<String, Object> old = jdbc.queryForMap("SELECT * FROM post WHERE id = 7");
    assertThat(old.get("MEMBER_ID")).isEqualTo(3L);
    assertThat(old.get("TITLE")).isEqualTo("남의 글");
    assertThat(old.get("CONTENT")).isEqualTo("남의 본문");
    assertThat(dbTime("created_at", 7)).isEqualTo(LocalDateTime.of(2026, 12, 3, 10, 0, 0));
    assertThat(dbTime("updated_at", 7)).isEqualTo(LocalDateTime.of(2026, 12, 3, 11, 30, 15));
  }

  // 9
  @Test
  void 열두시_정각_0_7초에_쓰면_응답과_DB의_두_시각이_모두_열두시_정각이다() throws Exception {
    // Given 고정 시계 2026-12-04 12:00:00.700

    // When
    ResultActions result = write(body("FREE", "제목", "본문"), access(1, 10, "OWNER"));

    // Then
    result
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.data.createdAt").value("2026-12-04T12:00:00+09:00"))
        .andExpect(jsonPath("$.data.updatedAt").value("2026-12-04T12:00:00+09:00"));
    long postId = data(result).path("postId").asLong();
    LocalDateTime noon = LocalDateTime.of(2026, 12, 4, 12, 0, 0);
    assertThat(dbTime("created_at", postId)).isEqualTo(noon);
    assertThat(dbTime("updated_at", postId)).isEqualTo(noon);
  }

  // 10
  @Test
  void 로그인_없음과_탈퇴한_회원은_401이고_본문_없음과_깨진_JSON은_400이며_글은_늘지_않는다() throws Exception {
    // Given / When / Then 로그인 안 함 (회귀 보호)
    write(body("FREE", "제목", "본문"), null).andExpect(status().isUnauthorized());
    // 탈퇴한 회원의 남은 Access + 틀린 입력 → 입력 400이 아니라 401
    write(body("free", "", ""), access(4, 10, "OWNER"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    // 활동 회원: 본문 없음, 깨진 JSON
    String token = access(1, 10, "OWNER");
    writeRaw(null, token)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
    writeRaw("{\"category\":", token)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
    assertThat(postCount()).isZero();
  }
}
