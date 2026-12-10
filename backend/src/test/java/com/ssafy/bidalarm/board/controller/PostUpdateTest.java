package com.ssafy.bidalarm.board.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.board.dto.PostUpdate;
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

/** FR-BOARD-01.3 글 고치기 PUT /api/posts/{postId}. H2 + 고정 시계(KST 2026-12-04 12:00:00.700). */
@SpringBootTest
@AutoConfigureMockMvc
class PostUpdateTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String CATEGORY_MSG = "카테고리를 골라 주세요";
  private static final String TITLE_LEN_MSG = "제목은 1~100자로 입력해 주세요";
  private static final String CONTENT_EMPTY_MSG = "내용을 입력해 주세요";
  private static final String FORBIDDEN_MSG = "내가 쓴 글만 고칠 수 있어요";
  private static final String NOT_FOUND_MSG = "글을 찾을 수 없어요";

  /** 하루 전에 쓴 글(글쓴이 2, MEMBER). */
  private static final long TARGET = 100;

  /** 다른 회사 회원(3)의 글. 고치기가 건드리면 안 된다. */
  private static final long OTHER = 200;

  /** 탈퇴한 회원(4)의 글. */
  private static final long GONE = 300;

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
    insertMember(5, 10, "fifth@member.test", "정다섯", "MEMBER", "ACTIVE");
    insertPost(TARGET, 2, "FREE", "옛 제목", "옛 본문", "2026-12-03 12:00:00", "2026-12-03 12:30:45");
    insertPost(OTHER, 3, "QUESTION", "남의 글", "남의 본문", "2026-12-03 10:00:00", "2026-12-03 11:30:15");
    insertPost(GONE, 4, "FREE", "탈퇴 글", "탈퇴 본문", "2026-12-03 09:00:00", "2026-12-03 09:10:20");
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

  private void insertPost(
      long id,
      long memberId,
      String category,
      String title,
      String content,
      String createdAt,
      String updatedAt) {
    jdbc.update(
        "INSERT INTO post (id, member_id, category, title, content, created_at, updated_at)"
            + " VALUES (?, ?, ?, ?, ?, ?, ?)",
        id,
        memberId,
        category,
        title,
        content,
        createdAt,
        updatedAt);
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

  private ResultActions edit(String postId, Map<String, Object> body, String accessToken)
      throws Exception {
    return editRaw(postId, objectMapper.writeValueAsString(body), accessToken);
  }

  private ResultActions edit(long postId, Map<String, Object> body, String accessToken)
      throws Exception {
    return edit(String.valueOf(postId), body, accessToken);
  }

  private ResultActions editRaw(String postId, String json, String accessToken) throws Exception {
    var request = put("/api/posts/" + postId).contentType(MediaType.APPLICATION_JSON);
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

  private Map<String, Object> row(long postId) {
    return jdbc.queryForMap("SELECT * FROM post WHERE id = ?", postId);
  }

  private LocalDateTime dbTime(String column, long postId) {
    Timestamp t =
        jdbc.queryForObject(
            "SELECT " + column + " FROM post WHERE id = ?", Timestamp.class, postId);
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
  void 쓴_회원이_세_칸을_모두_바꾸면_200과_새_값이고_다시_봐도_같고_고친_시각만_바뀐다() throws Exception {
    // Given 구성원(2)이 하루 전에 쓴 글, 다른 글(200, 300)
    String token = access(2, 10, "MEMBER");
    Map<String, Object> otherBefore = row(OTHER);
    Map<String, Object> goneBefore = row(GONE);

    // When 세 칸을 모두 다른 값으로 (제목은 앞뒤 공백을 붙임)
    ResultActions result = edit(TARGET, body("QUESTION", "  새 제목  ", "새 본문\n둘째 줄"), token);

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.postId").value(TARGET))
        .andExpect(jsonPath("$.data.category").value("QUESTION"))
        .andExpect(jsonPath("$.data.title").value("새 제목"))
        .andExpect(jsonPath("$.data.content").value("새 본문\n둘째 줄"))
        .andExpect(jsonPath("$.data.mine").value(true))
        .andExpect(jsonPath("$.data.author.companyId").value(10))
        .andExpect(jsonPath("$.data.author.companyName").value("가나다건설"))
        .andExpect(jsonPath("$.data.author.withdrawn").value(false))
        .andExpect(jsonPath("$.data.createdAt").value("2026-12-03T12:00:00+09:00"))
        .andExpect(jsonPath("$.data.updatedAt").value("2026-12-04T12:00:00+09:00"));
    JsonNode updated = data(result);
    assertThat(keys(updated))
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
    JsonNode viewed = data(view(TARGET, token).andExpect(status().isOk()));
    assertThat(viewed).isEqualTo(updated);
    Map<String, Object> after = row(TARGET);
    assertThat(after.get("CATEGORY")).isEqualTo("QUESTION");
    assertThat(after.get("TITLE")).isEqualTo("새 제목");
    assertThat(after.get("CONTENT")).isEqualTo("새 본문\n둘째 줄");
    assertThat(after.get("MEMBER_ID")).isEqualTo(2L);
    assertThat(dbTime("created_at", TARGET)).isEqualTo(LocalDateTime.of(2026, 12, 3, 12, 0, 0));
    assertThat(dbTime("updated_at", TARGET)).isEqualTo(LocalDateTime.of(2026, 12, 4, 12, 0, 0));
    assertThat(row(OTHER)).isEqualTo(otherBefore);
    assertThat(row(GONE)).isEqualTo(goneBefore);
  }

  // 2
  @Test
  void 세_칸이_지금_값과_모두_같아도_200이고_고친_시각이_바뀐다() throws Exception {
    // Given 같은 값 그대로, 고친 시각은 12-03 12:30:45
    String token = access(2, 10, "MEMBER");

    // When
    ResultActions result = edit(TARGET, body("FREE", "옛 제목", "옛 본문"), token);

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.title").value("옛 제목"))
        .andExpect(jsonPath("$.data.updatedAt").value("2026-12-04T12:00:00+09:00"));
    assertThat(dbTime("updated_at", TARGET)).isEqualTo(LocalDateTime.of(2026, 12, 4, 12, 0, 0));
    assertThat(dbTime("created_at", TARGET)).isEqualTo(LocalDateTime.of(2026, 12, 3, 12, 0, 0));
  }

  // 3
  @Test
  void 요청에_섞인_남의_memberId와_옛_createdAt은_무시하고_글쓴이와_만든_시각은_그대로다() throws Exception {
    // Given 다른 회원(3)의 번호와 옛 시각을 섞은 요청
    Map<String, Object> request = body("FREE", "새 제목", "새 본문");
    request.put("memberId", 3);
    request.put("createdAt", "2020-01-01T00:00:00+09:00");

    // When 구성원(2)이 고친다
    ResultActions result = edit(TARGET, request, access(2, 10, "MEMBER"));

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.mine").value(true))
        .andExpect(jsonPath("$.data.author.companyId").value(10))
        .andExpect(jsonPath("$.data.createdAt").value("2026-12-03T12:00:00+09:00"));
    assertThat(row(TARGET).get("MEMBER_ID")).isEqualTo(2L);
    assertThat(dbTime("created_at", TARGET)).isEqualTo(LocalDateTime.of(2026, 12, 3, 12, 0, 0));
  }

  // 4
  @Test
  void 남의_글은_다른_회사_같은_회사_구성원_같은_회사_대표_모두_403이고_입력이_틀려도_403이며_글은_그대로다() throws Exception {
    // Given 글쓴이는 구성원(2). 고치는 사람 셋
    String[] tokens = {
      access(3, 20, "OWNER"), // 다른 회사 회원
      access(5, 10, "MEMBER"), // 같은 회사 다른 구성원
      access(1, 10, "OWNER"), // 같은 회사 대표
    };
    Map<String, Object> before = row(TARGET);

    for (String token : tokens) {
      // When 맞는 입력
      ResultActions valid = edit(TARGET, body("QUESTION", "새 제목", "새 본문"), token);
      // Then
      expectError(valid, 403, "FORBIDDEN", FORBIDDEN_MSG);
      assertThat(row(TARGET)).isEqualTo(before);

      // When 틀린 입력도 입력 400이 아니라 403
      ResultActions invalid = edit(TARGET, body("free", "", ""), token);
      // Then
      expectError(invalid, 403, "FORBIDDEN", FORBIDDEN_MSG);
      assertThat(row(TARGET)).isEqualTo(before);
    }
  }

  // 5
  @Test
  void 쓴_회원이_카테고리_제목_본문을_틀리게_보내거나_JSON이_깨지면_400이고_글은_그대로다() throws Exception {
    // Given
    String token = access(2, 10, "MEMBER");
    Map<String, Object> before = row(TARGET);

    // When / Then 카테고리
    expectError(
        edit(TARGET, body("free", "새 제목", "새 본문"), token), 400, "INVALID_INPUT", CATEGORY_MSG);
    // 제목
    expectError(edit(TARGET, body("FREE", "", "새 본문"), token), 400, "INVALID_INPUT", TITLE_LEN_MSG);
    // 본문
    expectError(
        edit(TARGET, body("FREE", "새 제목", " \n "), token), 400, "INVALID_INPUT", CONTENT_EMPTY_MSG);
    // 깨진 JSON
    editRaw(String.valueOf(TARGET), "{\"category\":", token)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
    assertThat(row(TARGET)).isEqualTo(before);
  }

  // 6
  @Test
  void 없는_글은_입력이_틀려도_404이고_글_번호가_숫자가_아니면_400이다() throws Exception {
    // Given
    String token = access(2, 10, "MEMBER");

    // When / Then 없는 번호 + 틀린 입력 → 404
    expectError(edit(MISSING, body("free", "", ""), token), 404, "POST_NOT_FOUND", NOT_FOUND_MSG);
    // 숫자가 아닌 번호 → 400
    edit("abc", body("FREE", "새 제목", "새 본문"), token)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }

  // 7
  @Test
  void 로그인이_없거나_탈퇴한_회원이_자기_글이나_없는_글을_고치면_모두_401이고_글은_그대로다() throws Exception {
    // Given 탈퇴한 회원(4)의 남은 Access
    String gone = access(4, 10, "OWNER");
    Map<String, Object> targetBefore = row(TARGET);
    Map<String, Object> goneBefore = row(GONE);

    // When / Then 로그인 안 함 (회귀 보호)
    edit(TARGET, body("FREE", "새 제목", "새 본문"), null).andExpect(status().isUnauthorized());
    // 탈퇴한 회원이 자기 글: 맞는 입력, 틀린 입력
    for (Map<String, Object> request :
        List.of(body("FREE", "새 제목", "새 본문"), body("free", "", ""))) {
      edit(GONE, request, gone)
          .andExpect(status().isUnauthorized())
          .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    }
    // 탈퇴한 회원이 없는 글
    edit(MISSING, body("FREE", "새 제목", "새 본문"), gone)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    assertThat(row(GONE)).isEqualTo(goneBefore);
    assertThat(row(TARGET)).isEqualTo(targetBefore);
  }

  // 8
  @Test
  void 확인한_뒤_저장하기_직전에_글이_지워지면_404이고_500이_아니다() throws Exception {
    // Given 서비스가 글을 확인한 뒤 UPDATE를 부르기 직전에 다른 연결로 글을 지운다
    doAnswer(
            invocation -> {
              jdbc.update("DELETE FROM post WHERE id = ?", TARGET);
              // MyBatis 매퍼는 인터페이스라 callRealMethod()를 못 쓴다. 감싸지 않은 매퍼로 실제 UPDATE를 부른다
              PostUpdate update = invocation.getArgument(0);
              return sqlSession.getMapper(PostMapper.class).update(update);
            })
        .when(postMapper)
        .update(any(PostUpdate.class));

    // When
    ResultActions result = edit(TARGET, body("QUESTION", "새 제목", "새 본문"), access(2, 10, "MEMBER"));

    // Then
    expectError(result, 404, "POST_NOT_FOUND", NOT_FOUND_MSG);
    assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM post WHERE id = ?", Integer.class, TARGET))
        .isZero();
  }

  // 9 (#637 리뷰)
  @Test
  void 확인한_뒤_저장하기_직전에_글쓴이가_바뀌면_404이고_글은_그대로다() throws Exception {
    // Given 서비스가 글쓴이를 확인한 뒤 UPDATE를 부르기 직전에 글쓴이가 다른 회원(3)으로 바뀐다
    doAnswer(
            invocation -> {
              jdbc.update("UPDATE post SET member_id = 3 WHERE id = ?", TARGET);
              PostUpdate update = invocation.getArgument(0);
              return sqlSession.getMapper(PostMapper.class).update(update);
            })
        .when(postMapper)
        .update(any(PostUpdate.class));

    // When
    ResultActions result = edit(TARGET, body("QUESTION", "새 제목", "새 본문"), access(2, 10, "MEMBER"));

    // Then SQL 조건의 글쓴이 번호가 막는다
    expectError(result, 404, "POST_NOT_FOUND", NOT_FOUND_MSG);
    Map<String, Object> after = row(TARGET);
    assertThat(after.get("MEMBER_ID")).isEqualTo(3L);
    assertThat(after.get("CATEGORY")).isEqualTo("FREE");
    assertThat(after.get("TITLE")).isEqualTo("옛 제목");
    assertThat(after.get("CONTENT")).isEqualTo("옛 본문");
  }
}
