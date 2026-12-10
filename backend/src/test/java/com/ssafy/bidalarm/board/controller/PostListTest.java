package com.ssafy.bidalarm.board.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** FR-BOARD-02.1 글 목록 GET /api/posts. H2 + 고정 시계(KST 2026-12-04 10:00). */
@SpringBootTest
@AutoConfigureMockMvc
class PostListTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String WRITER_NAME = "홍길동";
  private static final String WRITER_EMAIL = "hong@writer.test";
  private static final String BODY_TEXT = "비밀본문조각";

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
  @Autowired AccessTokenProvider accessTokenProvider;

  @Value("${auth.jwt.secret}")
  String secret;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    insertMember(1, 10, WRITER_EMAIL, WRITER_NAME, "ACTIVE");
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

  private void insertPost(
      long id, String category, String title, String createdAt, String updatedAt) {
    jdbc.update(
        "INSERT INTO post (id, member_id, category, title, content, created_at, updated_at)"
            + " VALUES (?, 1, ?, ?, ?, ?, ?)",
        id,
        category,
        title,
        BODY_TEXT,
        createdAt,
        updatedAt);
  }

  private void insertPost(long id, String category, String title) {
    insertPost(id, category, title, "2026-12-03 10:00:00", "2026-12-03 10:00:00");
  }

  /** params는 이름, 값, 이름, 값 순서. */
  private ResultActions list(String accessToken, String... params) throws Exception {
    MockHttpServletRequestBuilder request = get("/api/posts");
    for (int i = 0; i < params.length; i += 2) {
      request.param(params[i], params[i + 1]);
    }
    if (accessToken != null) {
      request.header("Authorization", "Bearer " + accessToken);
    }
    return mockMvc.perform(request);
  }

  private JsonNode data(ResultActions r) throws Exception {
    return objectMapper.readTree(r.andReturn().getResponse().getContentAsString()).path("data");
  }

  private List<Long> postIds(JsonNode data) {
    List<Long> ids = new ArrayList<>();
    data.path("items").forEach(item -> ids.add(item.path("postId").asLong()));
    return ids;
  }

  private List<String> keys(JsonNode node) {
    List<String> keys = new ArrayList<>();
    node.fieldNames().forEachRemaining(keys::add);
    return keys;
  }

  private List<Long> range(long from, long to) {
    List<Long> ids = new ArrayList<>();
    for (long i = from; i <= to; i++) {
      ids.add(i);
    }
    return ids;
  }

  // 1
  @Test
  void 로그인_없이_글_목록을_보면_한_줄의_키_6개와_author_키_3개뿐이고_이름_이메일_본문이_없다() throws Exception {
    // Given 글 하나, 로그인 안 함
    insertPost(7, "QUESTION", "지역 제한 질문");

    // When
    ResultActions result = list(null);
    String body = result.andReturn().getResponse().getContentAsString();

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.items.length()").value(1))
        .andExpect(jsonPath("$.data.items[0].postId").value(7))
        .andExpect(jsonPath("$.data.items[0].category").value("QUESTION"))
        .andExpect(jsonPath("$.data.items[0].title").value("지역 제한 질문"))
        .andExpect(jsonPath("$.data.items[0].author.companyId").value(10))
        .andExpect(jsonPath("$.data.items[0].author.companyName").value("가나다건설"))
        .andExpect(jsonPath("$.data.items[0].author.withdrawn").value(false))
        .andExpect(jsonPath("$.data.items[0].createdAt").value("2026-12-03T10:00:00+09:00"));
    JsonNode data = objectMapper.readTree(body).path("data");
    assertThat(keys(data)).containsExactlyInAnyOrder("items", "page", "size", "totalCount");
    JsonNode item = data.path("items").path(0);
    assertThat(keys(item))
        .containsExactlyInAnyOrder(
            "postId", "category", "title", "author", "createdAt", "commentCount", "bid");
    assertThat(keys(item.path("author")))
        .containsExactlyInAnyOrder("companyId", "companyName", "withdrawn");
    assertThat(body)
        .doesNotContain(WRITER_NAME)
        .doesNotContain(WRITER_EMAIL)
        .doesNotContain(BODY_TEXT);
  }

  // 2
  @Test
  void 최신순이고_같은_초면_번호가_큰_글이_먼저이며_글을_고쳐도_순서가_그대로다() throws Exception {
    // Given 번호 순서와 시각 순서가 엇갈림. 2·3은 같은 초, 5는 가장 오래됐지만 가장 늦게 고침
    insertPost(5, "FREE", "가장 오래된 글", "2026-12-03 09:00:00", "2026-12-04 09:30:00");
    insertPost(2, "FREE", "같은 초 번호 작음", "2026-12-03 10:00:00", "2026-12-03 10:00:00");
    insertPost(3, "FREE", "같은 초 번호 큼", "2026-12-03 10:00:00", "2026-12-03 10:00:00");

    // When
    ResultActions result = list(null);

    // Then
    result.andExpect(status().isOk());
    assertThat(postIds(data(result))).containsExactly(3L, 2L, 5L);
  }

  // 3
  @Test
  void 글_25개는_1쪽_20개_2쪽_5개이고_3쪽과_큰_쪽은_빈_목록이며_totalCount는_모두_25다() throws Exception {
    // Given 글 25개. 번호가 클수록 오래된 글(1번이 가장 최신)
    for (int i = 1; i <= 25; i++) {
      String createdAt = String.format("2026-12-03 10:%02d:00", 26 - i);
      insertPost(i, "FREE", "글 " + i, createdAt, createdAt);
    }

    // When / Then
    ResultActions page1 = list(null, "page", "1");
    page1.andExpect(status().isOk()).andExpect(jsonPath("$.data.totalCount").value(25));
    assertThat(postIds(data(page1))).containsExactlyElementsOf(range(1, 20));

    ResultActions page2 = list(null, "page", "2");
    page2.andExpect(status().isOk()).andExpect(jsonPath("$.data.totalCount").value(25));
    assertThat(postIds(data(page2))).containsExactlyElementsOf(range(21, 25));

    for (String page : new String[] {"3", "2147483647"}) {
      ResultActions empty = list(null, "page", page);
      empty
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.data.items.length()").value(0))
          .andExpect(jsonPath("$.data.totalCount").value(25));
    }
  }

  // 4
  @Test
  void 글이_없으면_빈_목록과_totalCount_0_page_1_size_20이다() throws Exception {
    // Given 글 없음

    // When / Then
    list(null)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items.length()").value(0))
        .andExpect(jsonPath("$.data.totalCount").value(0))
        .andExpect(jsonPath("$.data.page").value(1))
        .andExpect(jsonPath("$.data.size").value(20));
  }

  // 5
  @Test
  void category가_QUESTION이면_질문_글만_나오고_빈_값이면_전체다() throws Exception {
    // Given 질문 2개, 자유 1개
    insertPost(1, "QUESTION", "질문 하나", "2026-12-03 10:01:00", "2026-12-03 10:01:00");
    insertPost(2, "FREE", "자유 글", "2026-12-03 10:02:00", "2026-12-03 10:02:00");
    insertPost(3, "QUESTION", "질문 둘", "2026-12-03 10:03:00", "2026-12-03 10:03:00");

    // When / Then
    ResultActions question = list(null, "category", "QUESTION");
    question.andExpect(status().isOk()).andExpect(jsonPath("$.data.totalCount").value(2));
    assertThat(postIds(data(question))).containsExactly(3L, 1L);

    ResultActions all = list(null, "category", "");
    all.andExpect(status().isOk()).andExpect(jsonPath("$.data.totalCount").value(3));
    assertThat(postIds(data(all))).containsExactly(3L, 2L, 1L);
  }

  // 6
  @Test
  void category가_소문자_뒤_공백_공백뿐이면_400_INVALID_INPUT이다() throws Exception {
    // Given
    insertPost(1, "FREE", "자유 글");

    // When / Then
    for (String category : new String[] {"free", "FREE ", " "}) {
      list(null, "category", category)
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.success").value(false))
          .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
    }
  }

  // 7
  @Test
  void page_size가_범위를_벗어나면_400이고_경계값은_200이며_빈_값은_기본값이다() throws Exception {
    // Given
    insertPost(1, "FREE", "글 하나", "2026-12-03 10:01:00", "2026-12-03 10:01:00");
    insertPost(2, "FREE", "글 둘", "2026-12-03 10:02:00", "2026-12-03 10:02:00");

    // When / Then 400
    String[][] bad = {
      {"page", "0"}, {"page", "abc"}, {"size", "0"}, {"size", "101"},
    };
    for (String[] param : bad) {
      list(null, param[0], param[1])
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
    }

    // size 경계
    list(null, "size", "1")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items.length()").value(1))
        .andExpect(jsonPath("$.data.size").value(1));
    list(null, "size", "100")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.size").value(100));

    // 빈 값은 기본값
    list(null, "page", "", "size", "")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.page").value(1))
        .andExpect(jsonPath("$.data.size").value(20));
  }

  // 8
  @Test
  void 회사명을_바꾸면_새_이름으로_보이고_글쓴이가_탈퇴하면_회사_정보가_null이며_글은_남는다() throws Exception {
    // Given 글 하나, 회사명 변경
    insertPost(7, "FREE", "자유 글");
    jdbc.update("UPDATE company SET name = '새이름산업' WHERE id = 10");

    // When / Then 새 회사명
    list(null)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items[0].author.companyName").value("새이름산업"))
        .andExpect(jsonPath("$.data.items[0].author.companyId").value(10))
        .andExpect(jsonPath("$.data.items[0].author.withdrawn").value(false));

    // Given 탈퇴
    jdbc.update("UPDATE member SET status = 'INACTIVE' WHERE id = 1");

    // When
    ResultActions result = list(null);

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.data.totalCount").value(1));
    JsonNode item = data(result).path("items").path(0);
    assertThat(item.path("postId").asLong()).isEqualTo(7L);
    assertThat(item.path("author").has("companyId")).isTrue();
    assertThat(item.path("author").path("companyId").isNull()).isTrue();
    assertThat(item.path("author").has("companyName")).isTrue();
    assertThat(item.path("author").path("companyName").isNull()).isTrue();
    assertThat(item.path("author").path("withdrawn").asBoolean()).isTrue();
  }

  // 9
  @Test
  void 만료된_Access는_401이고_탈퇴한_회원의_남은_Access는_200이다() throws Exception {
    // Given 어제 09:30 발급 → 10:00 만료된 Access, 탈퇴한 회원의 남은 Access
    insertPost(7, "FREE", "자유 글");
    Clock past = Clock.fixed(Instant.parse("2026-12-03T00:30:00Z"), KST);
    String expired = new AccessTokenProvider(secret, past).issue(1L, 10L, "OWNER").token();
    String remaining = accessTokenProvider.issue(1L, 10L, "OWNER").token();
    jdbc.update("UPDATE member SET status = 'INACTIVE' WHERE id = 1");

    // When / Then
    list(expired)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    list(remaining).andExpect(status().isOk());
  }
}
