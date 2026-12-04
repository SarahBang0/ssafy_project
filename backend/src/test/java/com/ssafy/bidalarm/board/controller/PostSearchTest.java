package com.ssafy.bidalarm.board.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.board.mapper.PostMapper;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** FR-BOARD-02.2 글 목록 검색어 GET /api/posts?keyword=. H2 + 고정 시계(KST 2026-12-04 10:00). */
@SpringBootTest
@AutoConfigureMockMvc
class PostSearchTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String COMPANY_NAME = "가나다건설";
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
  @Autowired SqlSessionTemplate sqlSession;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, ?)", COMPANY_NAME);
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
      long id, String category, String title, String content, String createdAt) {
    insertPostBy(1, id, category, title, content, createdAt);
  }

  private void insertPostBy(
      long memberId, long id, String category, String title, String content, String createdAt) {
    jdbc.update(
        "INSERT INTO post (id, member_id, category, title, content, created_at, updated_at)"
            + " VALUES (?, ?, ?, ?, ?, ?, ?)",
        id,
        memberId,
        category,
        title,
        content,
        createdAt,
        createdAt);
  }

  /** 분 단위로 시각이 다른 글. */
  private void insertPost(long id, String title, String content) {
    insertPost(id, "FREE", title, content, String.format("2026-12-03 10:%02d:00", id));
  }

  /** params는 이름, 값, 이름, 값 순서. */
  private ResultActions list(String... params) throws Exception {
    MockHttpServletRequestBuilder request = get("/api/posts");
    for (int i = 0; i < params.length; i += 2) {
      request.param(params[i], params[i + 1]);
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

  private List<Long> search(String keyword) throws Exception {
    ResultActions r = list("keyword", keyword);
    r.andExpect(status().isOk());
    return postIds(data(r));
  }

  // 1
  @Test
  void 낱말이_제목에만_또는_본문에만_있는_글이_나오고_둘_다_없는_글은_빠진다() throws Exception {
    // Given
    insertPost(1, "지역 공고 문의", "내용 없음");
    insertPost(2, "제목은 다른 글", "우리 지역은 어디인가요");
    insertPost(3, "전혀 다른 글", "아무 상관 없는 내용");

    // When
    ResultActions result = list("keyword", "지역");

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.data.totalCount").value(2));
    assertThat(postIds(data(result))).containsExactly(2L, 1L);
  }

  // 2
  @Test
  void 두_낱말이_모두_있는_글만_나오고_공백_종류가_달라도_결과가_같다() throws Exception {
    // Given 1은 제목·본문에 나뉨, 2·3은 한 낱말만, 4는 제목에 둘 다
    insertPost(1, "지역 안내", "제한 조건 설명");
    insertPost(2, "지역 공지", "관계 없는 내용");
    insertPost(3, "관계 없는 글", "제한 사항만 있음");
    insertPost(4, "지역 제한 질문", "내용 없음");

    // When / Then
    for (String keyword :
        new String[] {"지역 제한", "지역    제한", "지역\u3000제한", "지역\t제한", " 지역 \u3000\t 제한 ", "제한 지역"}) {
      assertThat(search(keyword)).as("keyword=[%s]", keyword).containsExactly(4L, 1L);
    }
  }

  // 3
  @Test
  void 대소문자를_구분하지_않고_제목과_본문_모두에서_찾는다() throws Exception {
    // Given 대문자 제목, 소문자 본문, 섞인 제목, 맞지 않는 글
    insertPost(1, "ABC 안내", "내용 없음");
    insertPost(2, "제목은 다름", "본문에 abc 있음");
    insertPost(3, "AbC 혼합", "내용 없음");
    insertPost(4, "제목은 다름", "본문에 aBd 있음");

    // When / Then
    assertThat(search("abc")).containsExactly(3L, 2L, 1L);
    assertThat(search("ABC")).containsExactly(3L, 2L, 1L);
  }

  // 4
  @Test
  void 퍼센트_밑줄_느낌표_역슬래시는_글자_그대로_찾는다() throws Exception {
    // Given
    insertPost(1, "할인 안내", "100% 적용");
    insertPost(2, "금액 안내", "1000원 적용");
    insertPost(3, "이름 안내", "a_b 형식");
    insertPost(4, "이름 안내", "aXb 형식");
    insertPost(5, "경고", "주의!");
    insertPost(6, "경로", "C:\\dir");
    insertPost(7, "평범한 글", "특수 글자 없음");

    // When / Then
    assertThat(search("100%")).containsExactly(1L);
    assertThat(search("a_b")).containsExactly(3L);
    assertThat(search("!")).containsExactly(5L);
    assertThat(search("\\")).containsExactly(6L);
  }

  // 5
  @Test
  void 검색어와_카테고리를_함께_쓰면_둘_다_맞는_글만_나오고_쪽과_totalCount도_그_결과로_센다() throws Exception {
    // Given 11~14는 같은 초(넣는 순서는 번호와 섞음), 15는 더 오래됨
    String same = "2026-12-03 10:00:00";
    insertPost(12, "QUESTION", "지역 질문 둘", "내용", same);
    insertPost(14, "QUESTION", "지역 질문 넷", "내용", same);
    insertPost(11, "QUESTION", "지역 질문 하나", "내용", same);
    insertPost(13, "QUESTION", "지역 질문 셋", "내용", same);
    insertPost(15, "QUESTION", "지역 질문 오래됨", "내용", "2026-12-03 09:00:00");
    insertPost(21, "FREE", "지역 자유 글", "내용", same); // 검색어만 맞음
    insertPost(22, "QUESTION", "다른 질문", "내용", same); // 카테고리만 맞음

    // When / Then
    ResultActions page1 = list("keyword", "지역", "category", "QUESTION", "size", "2", "page", "1");
    page1.andExpect(status().isOk()).andExpect(jsonPath("$.data.totalCount").value(5));
    assertThat(postIds(data(page1))).containsExactly(14L, 13L);

    ResultActions page2 = list("keyword", "지역", "category", "QUESTION", "size", "2", "page", "2");
    page2.andExpect(status().isOk()).andExpect(jsonPath("$.data.totalCount").value(5));
    assertThat(postIds(data(page2))).containsExactly(12L, 11L);

    ResultActions page3 = list("keyword", "지역", "category", "QUESTION", "size", "2", "page", "3");
    page3.andExpect(status().isOk()).andExpect(jsonPath("$.data.totalCount").value(5));
    assertThat(postIds(data(page3))).containsExactly(15L);
  }

  // 6
  @Test
  void 빈_값과_공백뿐은_전체이고_100자는_200_101자는_400이며_이모지는_2자로_센다() throws Exception {
    // Given
    String hundred = "가".repeat(100);
    String emoji50 = "😀".repeat(50);
    insertPost(1, "백자 글", "앞 " + hundred + " 뒤");
    insertPost(2, "이모지 글", "앞 " + emoji50 + " 뒤");
    insertPost(3, "평범한 글", "내용 없음");

    // When / Then 빈 값·공백뿐(전각 포함)은 전체
    for (String keyword : new String[] {"", "   ", "\u3000\u3000", " \u3000\t "}) {
      ResultActions all = list("keyword", keyword);
      all.andExpect(status().isOk()).andExpect(jsonPath("$.data.totalCount").value(3));
      assertThat(postIds(data(all))).as("keyword=[%s]", keyword).containsExactly(3L, 2L, 1L);
    }

    // 앞뒤 공백을 붙인 100자는 200, 그 100자가 본문에 있는 글만
    ResultActions ok100 = list("keyword", " " + hundred + "\u3000");
    ok100.andExpect(status().isOk()).andExpect(jsonPath("$.data.totalCount").value(1));
    assertThat(postIds(data(ok100))).containsExactly(1L);

    // 101자는 400
    list("keyword", hundred + "가")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));

    // 이모지 50개(100자로 셈)는 200, 51개는 400
    ResultActions okEmoji = list("keyword", emoji50);
    okEmoji.andExpect(status().isOk()).andExpect(jsonPath("$.data.totalCount").value(1));
    assertThat(postIds(data(okEmoji))).containsExactly(2L);

    list("keyword", "😀".repeat(51))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }

  // 7
  @Test
  void 회사명_이름_이메일에만_있는_낱말로는_못_찾고_탈퇴한_회원의_글은_찾아진다() throws Exception {
    // Given 글쓴이 1(ACTIVE)의 글, 탈퇴한 회원 2의 글
    insertPost(1, "평범한 제목", "평범한 본문");
    jdbc.update("INSERT INTO company (id, name) VALUES (20, '다라마상사')");
    insertMember(2, 20, "gone@writer.test", "김탈퇴", "INACTIVE");
    insertPostBy(2, 2, "FREE", "탈퇴자 제목", "유일한낱말 포함", "2026-12-03 10:30:00");

    // When / Then 회사명·이름·이메일에만 있는 낱말은 빈 결과
    for (String word : new String[] {COMPANY_NAME, WRITER_NAME, WRITER_EMAIL}) {
      list("keyword", word)
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.data.items.length()").value(0))
          .andExpect(jsonPath("$.data.totalCount").value(0));
    }

    // 탈퇴한 회원의 글은 낱말로 찾아지고 탈퇴 표시
    ResultActions result = list("keyword", "유일한낱말");
    result.andExpect(status().isOk()).andExpect(jsonPath("$.data.totalCount").value(1));
    JsonNode item = data(result).path("items").path(0);
    assertThat(item.path("postId").asLong()).isEqualTo(2L);
    assertThat(item.path("author").path("withdrawn").asBoolean()).isTrue();
    assertThat(item.path("author").path("companyId").isNull()).isTrue();
    assertThat(item.path("author").path("companyName").isNull()).isTrue();
  }

  // 8 (#633 리뷰)
  @Test
  void 목록_SQL은_같은_초면_번호가_큰_글_먼저로_정렬한다() {
    // Given H2는 (created_at, id) 인덱스를 거꾸로 읽어 id DESC가 없어도 순서가 맞는다. 그래서 순서 대신 SQL을 본다
    Map<String, Object> params =
        Map.of("category", "FREE", "keywords", List.of("지역"), "limit", 20, "offset", 0L);

    // When
    String sql =
        sqlSession
            .getConfiguration()
            .getMappedStatement(PostMapper.class.getName() + ".findPage")
            .getBoundSql(params)
            .getSql();

    // Then
    assertThat(sql).containsIgnoringWhitespaces("ORDER BY p.created_at DESC, p.id DESC");
  }
}
