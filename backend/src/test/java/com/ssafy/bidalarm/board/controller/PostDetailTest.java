package com.ssafy.bidalarm.board.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** FR-BOARD-01.1 글 보기 GET /api/posts/{postId}. H2 + 고정 시계(KST 2026-12-04 10:00). */
@SpringBootTest
@AutoConfigureMockMvc
class PostDetailTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final long POST_ID = 7;
  private static final String WRITER_NAME = "홍길동";
  private static final String WRITER_EMAIL = "hong@writer.test";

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
    jdbc.update("INSERT INTO company (id, name) VALUES (20, '라마바설비')");
    insertMember(1, 10, WRITER_EMAIL, WRITER_NAME, "OWNER", "ACTIVE");
    insertMember(2, 10, "other@member.test", "박둘째", "MEMBER", "ACTIVE");
    insertMember(3, 20, "third@member.test", "최셋째", "OWNER", "ACTIVE");
    insertPost(POST_ID, 1, "QUESTION", "지역 제한 질문", "본문입니다");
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

  private void insertPost(long id, long memberId, String category, String title, String content) {
    jdbc.update(
        "INSERT INTO post (id, member_id, category, title, content, created_at, updated_at)"
            + " VALUES (?, ?, ?, ?, ?, '2026-12-03 10:00:00', '2026-12-03 11:30:15')",
        id,
        memberId,
        category,
        title,
        content);
  }

  private String access(long memberId, long companyId) {
    return accessTokenProvider.issue(memberId, companyId, "OWNER").token();
  }

  private ResultActions view(String postId, String accessToken) throws Exception {
    var request = get("/api/posts/" + postId);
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

  // 1
  @Test
  void 로그인_없이_글을_보면_키_8개와_author_키_3개뿐이고_mine은_false이며_이름_이메일이_없다() throws Exception {
    // Given 글 하나, 로그인 안 함

    // When
    ResultActions result = view("7", null);
    String body = result.andReturn().getResponse().getContentAsString();

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.postId").value(7))
        .andExpect(jsonPath("$.data.category").value("QUESTION"))
        .andExpect(jsonPath("$.data.title").value("지역 제한 질문"))
        .andExpect(jsonPath("$.data.content").value("본문입니다"))
        .andExpect(jsonPath("$.data.mine").value(false));
    JsonNode data = objectMapper.readTree(body).path("data");
    assertThat(keys(data))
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
    assertThat(keys(data.path("author")))
        .containsExactlyInAnyOrder("companyId", "companyName", "withdrawn");
    assertThat(data.path("createdAt").asText()).isEqualTo("2026-12-03T10:00:00+09:00");
    assertThat(data.path("updatedAt").asText()).isEqualTo("2026-12-03T11:30:15+09:00");
    assertThat(body).doesNotContain(WRITER_NAME).doesNotContain(WRITER_EMAIL);
  }

  // 2
  @Test
  void mine은_쓴_회원이_볼_때만_true이고_같은_회사의_다른_회원은_false다() throws Exception {
    // Given 글쓴이(1)와 같은 회사의 다른 회원(2)

    // When / Then
    view("7", access(1, 10))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.mine").value(true));
    view("7", access(2, 10))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.mine").value(false));
  }

  // 3
  @Test
  void 글을_쓴_뒤_회사명을_바꾸면_새_회사명이_보이고_회사_번호는_그대로다() throws Exception {
    // Given
    jdbc.update("UPDATE company SET name = '새이름산업' WHERE id = 10");

    // When
    ResultActions result = view("7", null);

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.author.companyName").value("새이름산업"))
        .andExpect(jsonPath("$.data.author.companyId").value(10))
        .andExpect(jsonPath("$.data.author.withdrawn").value(false));
  }

  // 4
  @Test
  void 글쓴이가_탈퇴하면_회사명과_번호가_null이고_withdrawn_true이며_제목_본문은_그대로다() throws Exception {
    // Given 글쓴이 탈퇴
    jdbc.update("UPDATE member SET status = 'INACTIVE' WHERE id = 1");

    // When / Then 비로그인, 탈퇴한 본인의 남은 Access 모두
    for (String token : new String[] {null, access(1, 10)}) {
      ResultActions result = view("7", token);
      result.andExpect(status().isOk());
      JsonNode data = data(result);
      assertThat(data.path("author").has("companyId")).isTrue();
      assertThat(data.path("author").path("companyId").isNull()).isTrue();
      assertThat(data.path("author").has("companyName")).isTrue();
      assertThat(data.path("author").path("companyName").isNull()).isTrue();
      assertThat(data.path("author").path("withdrawn").asBoolean()).isTrue();
      assertThat(data.path("mine").asBoolean(true)).isFalse();
      assertThat(data.path("title").asText()).isEqualTo("지역 제한 질문");
      assertThat(data.path("content").asText()).isEqualTo("본문입니다");
    }
  }

  // 5
  @Test
  void 본문의_script_줄바꿈_앞뒤_공백_이모지가_그대로_나온다() throws Exception {
    // Given
    String content = "  <script>alert(1)</script>\r\n둘째 줄 😀  ";
    jdbc.update("UPDATE post SET content = ? WHERE id = 7", content);

    // When
    ResultActions result = view("7", null);

    // Then
    result.andExpect(status().isOk());
    assertThat(data(result).path("content").asText()).isEqualTo(content);
  }

  // 6
  @Test
  void 없는_번호나_0이면_404_POST_NOT_FOUND다() throws Exception {
    // When / Then
    for (String id : new String[] {"999", "0"}) {
      view(id, null)
          .andExpect(status().isNotFound())
          .andExpect(jsonPath("$.success").value(false))
          .andExpect(jsonPath("$.error.code").value("POST_NOT_FOUND"))
          .andExpect(jsonPath("$.error.message").value("글을 찾을 수 없어요"));
    }
  }

  // 7
  @Test
  void 숫자가_아니거나_Long을_넘는_번호면_400_INVALID_INPUT이다() throws Exception {
    // When / Then
    for (String id : new String[] {"abc", "9223372036854775808"}) {
      view(id, null)
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.success").value(false))
          .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
    }
  }

  // 8
  @Test
  void 만료된_Access로_글을_보면_401이다() throws Exception {
    // Given 어제 09:30 발급 → 10:00 만료된 Access
    Clock past = Clock.fixed(Instant.parse("2026-12-03T00:30:00Z"), KST);
    String expired = new AccessTokenProvider(secret, past).issue(1L, 10L, "OWNER").token();

    // When / Then
    view("7", expired)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
  }

  // 9 (회귀 보호)
  @Test
  void 로그인_없이는_글_쓰기_고치기_지우기가_401이다() throws Exception {
    // When / Then
    mockMvc
        .perform(post("/api/posts").contentType(MediaType.APPLICATION_JSON).content("{}"))
        .andExpect(status().isUnauthorized());
    mockMvc
        .perform(put("/api/posts/7").contentType(MediaType.APPLICATION_JSON).content("{}"))
        .andExpect(status().isUnauthorized());
    mockMvc.perform(delete("/api/posts/7")).andExpect(status().isUnauthorized());
  }
}
