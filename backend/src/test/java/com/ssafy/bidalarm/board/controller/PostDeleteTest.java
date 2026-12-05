package com.ssafy.bidalarm.board.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.board.mapper.PostMapper;
import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** FR-BOARD-01.4 글 지우기 DELETE /api/posts/{postId}. H2. */
@SpringBootTest
@AutoConfigureMockMvc
class PostDeleteTest {

  private static final String FORBIDDEN_MSG = "내가 쓴 글만 지울 수 있어요";
  private static final String NOT_FOUND_MSG = "글을 찾을 수 없어요";

  /** 구성원(2)이 쓴 글. */
  private static final long TARGET = 100;

  /** 다른 회사 회원(3)의 글. 지우기가 건드리면 안 된다. */
  private static final long OTHER = 200;

  /** 탈퇴한 회원(4)의 글. */
  private static final long GONE = 300;

  private static final long MISSING = 9999;

  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired JdbcTemplate jdbc;
  @Autowired SqlSessionTemplate sqlSession;
  @Autowired AccessTokenProvider accessTokenProvider;

  // 5번에서만 stub한다. 테스트가 끝나면 Spring이 stub을 되돌린다.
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
    insertPost(GONE, 4, "BID_TALK", "탈퇴 글", "탈퇴 본문", "2026-12-03 09:00:00", "2026-12-03 09:10:20");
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

  private ResultActions remove(String postId, String accessToken) throws Exception {
    var request = delete("/api/posts/" + postId);
    if (accessToken != null) {
      request.header("Authorization", "Bearer " + accessToken);
    }
    return mockMvc.perform(request);
  }

  private ResultActions remove(long postId, String accessToken) throws Exception {
    return remove(String.valueOf(postId), accessToken);
  }

  private ResultActions view(long postId, String accessToken) throws Exception {
    return mockMvc.perform(
        get("/api/posts/" + postId).header("Authorization", "Bearer " + accessToken));
  }

  private Map<String, Object> row(long postId) {
    return jdbc.queryForMap("SELECT * FROM post WHERE id = ?", postId);
  }

  private int count(long postId) {
    return jdbc.queryForObject("SELECT COUNT(*) FROM post WHERE id = ?", Integer.class, postId);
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
  void 쓴_회원이_지우면_200과_null_data이고_행이_없어지며_다시_보면_404고_다른_글은_그대로다() throws Exception {
    // Given 구성원(2)의 글, 다른 글(200, 300)
    String token = access(2, 10, "MEMBER");
    Map<String, Object> otherBefore = row(OTHER);
    Map<String, Object> goneBefore = row(GONE);

    // When
    ResultActions result = remove(TARGET, token);

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data").value(nullValue()));
    JsonNode body = objectMapper.readTree(result.andReturn().getResponse().getContentAsString());
    assertThat(body.has("data")).isTrue();
    assertThat(count(TARGET)).isZero();
    expectError(view(TARGET, token), 404, "POST_NOT_FOUND", NOT_FOUND_MSG);
    assertThat(row(OTHER)).isEqualTo(otherBefore);
    assertThat(row(GONE)).isEqualTo(goneBefore);
  }

  // 2
  @Test
  void 남의_글은_다른_회사_같은_회사_구성원_같은_회사_대표_모두_403이고_글은_그대로다() throws Exception {
    // Given 글쓴이는 구성원(2). 지우는 사람 셋
    String[] tokens = {
      access(3, 20, "OWNER"), // 다른 회사 회원
      access(5, 10, "MEMBER"), // 같은 회사 다른 구성원
      access(1, 10, "OWNER"), // 같은 회사 대표
    };
    Map<String, Object> before = row(TARGET);

    for (String token : tokens) {
      // When
      ResultActions result = remove(TARGET, token);

      // Then
      expectError(result, 403, "FORBIDDEN", FORBIDDEN_MSG);
      assertThat(row(TARGET)).isEqualTo(before);
    }
  }

  // 3
  @Test
  void 없는_번호와_방금_지운_글은_404이고_글_번호가_숫자가_아니면_400이다() throws Exception {
    // Given
    String token = access(2, 10, "MEMBER");

    // When / Then 없는 번호
    expectError(remove(MISSING, token), 404, "POST_NOT_FOUND", NOT_FOUND_MSG);
    // 방금 지운 글: 첫 번째는 200
    remove(TARGET, token).andExpect(status().isOk());
    expectError(remove(TARGET, token), 404, "POST_NOT_FOUND", NOT_FOUND_MSG);
    // 숫자가 아닌 번호
    remove("abc", token)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }

  // 4
  @Test
  void 로그인이_없거나_탈퇴한_회원이_자기_글이나_없는_글을_지우면_모두_401이고_글은_그대로다() throws Exception {
    // Given 탈퇴한 회원(4)의 남은 Access
    String gone = access(4, 10, "OWNER");
    Map<String, Object> targetBefore = row(TARGET);
    Map<String, Object> goneBefore = row(GONE);

    // When / Then 로그인 안 함 (회귀 보호)
    remove(TARGET, null).andExpect(status().isUnauthorized());
    // 탈퇴한 회원이 자기 글
    remove(GONE, gone)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    // 탈퇴한 회원이 없는 글
    remove(MISSING, gone)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    assertThat(row(GONE)).isEqualTo(goneBefore);
    assertThat(row(TARGET)).isEqualTo(targetBefore);
  }

  // 5
  @Test
  void 확인한_뒤_지우기_직전에_글이_먼저_지워지면_404이고_500이_아니다() throws Exception {
    // Given 서비스가 글을 확인한 뒤 DELETE를 부르기 직전에 다른 연결로 글을 지운다
    doAnswer(
            invocation -> {
              jdbc.update("DELETE FROM post WHERE id = ?", TARGET);
              // MyBatis 매퍼는 인터페이스라 callRealMethod()를 못 쓴다. 감싸지 않은 매퍼로 실제 DELETE를 부른다
              long postId = invocation.getArgument(0);
              long memberId = invocation.getArgument(1);
              return sqlSession.getMapper(PostMapper.class).delete(postId, memberId);
            })
        .when(postMapper)
        .delete(anyLong(), anyLong());

    // When
    ResultActions result = remove(TARGET, access(2, 10, "MEMBER"));

    // Then
    expectError(result, 404, "POST_NOT_FOUND", NOT_FOUND_MSG);
    assertThat(count(TARGET)).isZero();
  }

  // 6 (#637 리뷰)
  @Test
  void 확인한_뒤_지우기_직전에_글쓴이가_바뀌면_404이고_글은_남는다() throws Exception {
    // Given 서비스가 글쓴이를 확인한 뒤 DELETE를 부르기 직전에 글쓴이가 다른 회원(3)으로 바뀐다
    doAnswer(
            invocation -> {
              jdbc.update("UPDATE post SET member_id = 3 WHERE id = ?", TARGET);
              long postId = invocation.getArgument(0);
              long memberId = invocation.getArgument(1);
              return sqlSession.getMapper(PostMapper.class).delete(postId, memberId);
            })
        .when(postMapper)
        .delete(anyLong(), anyLong());

    // When
    ResultActions result = remove(TARGET, access(2, 10, "MEMBER"));

    // Then SQL 조건의 글쓴이 번호가 막는다
    expectError(result, 404, "POST_NOT_FOUND", NOT_FOUND_MSG);
    assertThat(count(TARGET)).isEqualTo(1);
  }
}
