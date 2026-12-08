package com.ssafy.bidalarm.follow.controller;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * FR-FOLLOW-01.15 목록 줄의 최근 글 제목 latestPostTitle (01.12 회사 팔로워·01.13 내 팔로잉·01.14 내 회사 팔로워). post에는
 * 상태 칸이 없어 「ACTIVE 글」은 작성 회원 member.status = ACTIVE 기준이다 (01.10 회사 글 목록과 같음). H2 + 고정 시계(KST
 * 2026-12-08 12:00).
 */
@SpringBootTest
@AutoConfigureMockMvc
class LatestPostTitleTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final long A = 10; // 나(1번)가 속한 회사, C·D·F가 팔로우
  private static final long C = 30; // 글이 있는 회사 (회원 3 ACTIVE, 7 INACTIVE)
  private static final long D = 40; // 글이 없는 회사
  private static final long E = 50; // 회원이 모두 탈퇴한 회사
  private static final long F = 60; // 100자 제목 회사

  @TestConfiguration
  static class TestBeans {
    @Bean
    @Primary
    Clock fixedClock() {
      return Clock.fixed(Instant.parse("2026-12-08T03:00:00Z"), KST);
    }
  }

  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired JdbcTemplate jdbc;
  @Autowired AccessTokenProvider accessTokenProvider;

  @BeforeEach
  void setUp() {
    clean();
    insertCompany(A, "내회사", "설비 공사", "서울특별시");
    insertCompany(C, "나전기", "전기 공사", "대전광역시");
    insertCompany(D, "가설비", "설비 공사", "광주광역시");
    insertCompany(E, "휴면전기", "전기 공사", "인천광역시");
    insertCompany(F, "긴제목", "건설업", "부산광역시");
    insertMember(1, A, "me@member.test", "ACTIVE");
    insertMember(3, C, "c@member.test", "ACTIVE");
    insertMember(4, D, "d@member.test", "ACTIVE");
    insertMember(6, E, "e@member.test", "INACTIVE");
    insertMember(7, C, "c2@member.test", "INACTIVE");
    insertMember(8, F, "f@member.test", "ACTIVE");
    // C·D·E·F가 A를 팔로우, 나는 C·E를 팔로우
    follow(3, A, "2026-12-03 09:00:00");
    follow(4, A, "2026-12-03 10:00:00");
    follow(6, A, "2026-12-03 10:30:00");
    follow(8, A, "2026-12-03 10:40:00");
    follow(1, C, "2026-12-03 11:00:00");
    follow(1, E, "2026-12-03 12:00:00");
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM follow");
    jdbc.update("DELETE FROM post");
    jdbc.update("DELETE FROM refresh_token");
    jdbc.update("DELETE FROM member");
    jdbc.update("DELETE FROM company");
  }

  private void insertCompany(long id, String name, String industry, String region) {
    jdbc.update(
        "INSERT INTO company (id, name, industry, region) VALUES (?, ?, ?, ?)",
        id,
        name,
        industry,
        region);
  }

  private void insertMember(long id, long companyId, String email, String status) {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (?, ?, ?, 'x', '이름', 'OWNER', ?)",
        id,
        companyId,
        email,
        status);
  }

  private void follow(long memberId, long companyId, String at) {
    jdbc.update(
        "INSERT INTO follow (member_id, company_id, created_at) VALUES (?, ?, ?)",
        memberId,
        companyId,
        at);
  }

  private void post(long memberId, String title, String at) {
    jdbc.update(
        "INSERT INTO post (member_id, category, title, content, created_at, updated_at)"
            + " VALUES (?, 'FREE', ?, '본문', ?, ?)",
        memberId,
        title,
        at,
        at);
  }

  private String access(long memberId, long companyId) {
    return accessTokenProvider.issue(memberId, companyId, "OWNER").token();
  }

  private JsonNode items(String path, String accessToken) throws Exception {
    MockHttpServletRequestBuilder request = get(path);
    if (accessToken != null) {
      request.header("Authorization", "Bearer " + accessToken);
    }
    return objectMapper
        .readTree(mockMvc.perform(request).andReturn().getResponse().getContentAsString(UTF_8))
        .path("data")
        .path("items");
  }

  private JsonNode line(JsonNode items, long companyId) {
    for (JsonNode item : items) {
      if (item.path("companyId").asLong() == companyId) {
        return item;
      }
    }
    return null;
  }

  private JsonNode companyFollowers() throws Exception {
    return items("/api/companies/" + A + "/followers", null);
  }

  // 1
  @Test
  void 같은_시각_글_둘이면_글_번호_큰_것의_제목이_나온다() throws Exception {
    // Given C의 ACTIVE 글 둘(같은 시각), 먼저 넣은 글이 번호가 작다
    post(3, "먼저 쓴 글", "2026-12-07 10:00:00");
    post(3, "나중 번호 글", "2026-12-07 10:00:00");

    // When
    JsonNode c = line(companyFollowers(), C);

    // Then
    assertThat(c).isNotNull();
    assertThat(c.path("latestPostTitle").asText()).isEqualTo("나중 번호 글");
  }

  // 2
  @Test
  void 글이_없는_회사_줄은_latestPostTitle_키가_있고_값은_null이다() throws Exception {
    // Given D에는 글이 없다

    // When
    JsonNode d = line(companyFollowers(), D);

    // Then
    assertThat(d).isNotNull();
    assertThat(d.has("latestPostTitle")).isTrue();
    assertThat(d.get("latestPostTitle").isNull()).isTrue();
  }

  // 3
  @Test
  void 탈퇴한_회원의_더_새_글은_무시하고_ACTIVE_회원의_글이_나온다() throws Exception {
    // Given C의 ACTIVE 회원 글(오래됨)과 탈퇴 회원 7의 더 새 글
    post(3, "활동 회원 글", "2026-12-06 10:00:00");
    post(7, "탈퇴 회원 글", "2026-12-07 10:00:00");

    // When
    JsonNode c = line(companyFollowers(), C);

    // Then
    assertThat(c.path("latestPostTitle").asText()).isEqualTo("활동 회원 글");
  }

  // 4
  @Test
  void 제목이_100자여도_자르지_않고_그대로_나온다() throws Exception {
    // Given F의 100자 제목 글
    String title = "가".repeat(100);
    post(8, title, "2026-12-07 10:00:00");

    // When
    JsonNode f = line(companyFollowers(), F);

    // Then
    String actual = f.path("latestPostTitle").asText();
    assertThat(title).hasSize(100);
    assertThat(actual).hasSize(100).isEqualTo(title);
  }

  // 5-a
  @Test
  void 내_팔로잉_목록에도_최근_글_제목이_있고_탈퇴한_회사_줄은_null이다() throws Exception {
    // Given C에 ACTIVE 글, 탈퇴한 회사 E에는 (탈퇴 회원의) 글
    post(3, "C의 글", "2026-12-07 10:00:00");
    post(6, "E의 글", "2026-12-07 11:00:00");

    // When
    JsonNode items = items("/api/me/following", access(1, A));

    // Then
    assertThat(line(items, C).path("latestPostTitle").asText()).isEqualTo("C의 글");
    JsonNode e = line(items, E);
    assertThat(e.path("companyName").asText()).isEqualTo("탈퇴한 회사");
    assertThat(e.has("latestPostTitle")).isTrue();
    assertThat(e.get("latestPostTitle").isNull()).isTrue();
  }

  // 5-b
  @Test
  void 내_회사_팔로워_목록의_최근_글_제목은_01_12와_같은_값이다() throws Exception {
    // Given C에 ACTIVE 글
    post(3, "C의 글", "2026-12-07 10:00:00");

    // When
    JsonNode mine = items("/api/me/followers", access(1, A));
    JsonNode expected = items("/api/companies/" + A + "/followers", access(1, A));

    // Then
    assertThat(line(mine, C).path("latestPostTitle").asText()).isEqualTo("C의 글");
    assertThat(mine).isEqualTo(expected);
  }
}
