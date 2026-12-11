package com.ssafy.bidalarm.company.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** FR-USER-07.19 우리 회사 구성원 목록 (케이스 1~8). */
@SpringBootTest
@AutoConfigureMockMvc
class CompanyMembersTest {

  private static final String PATH = "/api/companies/me/members";

  @Autowired MockMvc mockMvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired AccessTokenProvider accessTokenProvider;
  @Autowired PasswordEncoder passwordEncoder;
  @Autowired ObjectMapper objectMapper;

  @BeforeEach
  void setUp() {
    clean();
    // 회사 10: 대표 1(12-03 09시, 가장 늦음) · 구성원 2(12-01) · 구성원 3(12-02)
    // 회사 11: 개인 회원 4, 회사 12: 구성원 없는 대표 5, 회사 20: 다른 회사 ACTIVE 회원 6
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    jdbc.update("INSERT INTO company (id, name) VALUES (11, '개인')");
    jdbc.update("INSERT INTO company (id, name) VALUES (12, '혼자회사')");
    jdbc.update("INSERT INTO company (id, name) VALUES (20, '다른회사')");
    insertMember(1, 10, "owner@a.com", "대표", "OWNER", "COMPANY", "ACTIVE", "2026-12-03 09:00:00");
    insertMember(2, 10, "m2@a.com", "구성원둘", "MEMBER", "COMPANY", "ACTIVE", "2026-12-01 09:00:00");
    insertMember(3, 10, "m3@a.com", "구성원셋", "MEMBER", "COMPANY", "ACTIVE", "2026-12-02 09:00:00");
    insertMember(4, 11, "solo@a.com", "개인", "OWNER", "PERSONAL", "ACTIVE", "2026-12-01 09:00:00");
    insertMember(5, 12, "alone@a.com", "홀로대표", "OWNER", "COMPANY", "ACTIVE", "2026-12-01 09:00:00");
    insertMember(6, 20, "other@a.com", "타사", "MEMBER", "COMPANY", "ACTIVE", "2026-12-01 09:00:00");
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM refresh_token");
    jdbc.update("DELETE FROM member");
    jdbc.update("DELETE FROM company");
  }

  private void insertMember(
      long id,
      long companyId,
      String email,
      String name,
      String role,
      String type,
      String status,
      String createdAt) {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status,"
            + " member_type, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
        id,
        companyId,
        email,
        passwordEncoder.encode("abcd1234"),
        name,
        role,
        status,
        type,
        createdAt);
  }

  private ResultActions getMembers(long memberId, long companyId, String role) throws Exception {
    String token = accessTokenProvider.issue(memberId, companyId, role).token();
    return mockMvc.perform(get(PATH).header("Authorization", "Bearer " + token));
  }

  private JsonNode dataOf(ResultActions result) throws Exception {
    String body = result.andReturn().getResponse().getContentAsString();
    return objectMapper.readTree(body).get("data");
  }

  private List<Long> idsOf(JsonNode data) {
    List<Long> ids = new ArrayList<>();
    data.forEach(n -> ids.add(n.get("id").asLong()));
    return ids;
  }

  // 1
  @Test
  void 대표가_부르면_대표가_맨_위이고_나머지는_합류_시각_오름차순이다() throws Exception {
    // Given 대표(1)의 created_at이 구성원보다 늦다

    // When
    ResultActions result = getMembers(1, 10, "OWNER");

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true));
    JsonNode data = dataOf(result);
    assertThat(data).hasSize(3);
    assertThat(data.get(0).get("role").asText()).isEqualTo("OWNER");
    assertThat(idsOf(data)).containsExactly(1L, 2L, 3L);
  }

  // 2
  @Test
  void 구성원이_불러도_대표가_부른_것과_같은_목록이다() throws Exception {
    // Given 같은 회사

    // When
    ResultActions result = getMembers(2, 10, "MEMBER");

    // Then
    result.andExpect(status().isOk());
    assertThat(idsOf(dataOf(result))).containsExactly(1L, 2L, 3L);
  }

  // 3
  @Test
  void 탈퇴한_구성원과_다른_회사_회원은_목록에_없다() throws Exception {
    // Given 같은 회사 INACTIVE 구성원 7
    insertMember(7, 10, "m7@a.com", "탈퇴", "MEMBER", "COMPANY", "INACTIVE", "2026-12-01 10:00:00");

    // When
    ResultActions result = getMembers(1, 10, "OWNER");

    // Then
    result.andExpect(status().isOk());
    assertThat(idsOf(dataOf(result))).containsExactly(1L, 2L, 3L).doesNotContain(6L, 7L);
  }

  // 4
  @Test
  void 구성원이_없는_대표는_자기_한_줄만_받는다() throws Exception {
    // Given 회사 12에는 대표 5만 있다

    // When
    ResultActions result = getMembers(5, 12, "OWNER");

    // Then
    result.andExpect(status().isOk());
    JsonNode data = dataOf(result);
    assertThat(data).hasSize(1);
    assertThat(data.get(0).get("id").asLong()).isEqualTo(5L);
  }

  // 5
  @Test
  void 합류_시각이_같으면_id_오름차순이다() throws Exception {
    // Given 구성원 9·8이 같은 시각에 합류 (id가 큰 쪽을 먼저 넣는다)
    insertMember(9, 10, "m9@a.com", "아홉", "MEMBER", "COMPANY", "ACTIVE", "2026-12-04 09:00:00");
    insertMember(8, 10, "m8@a.com", "여덟", "MEMBER", "COMPANY", "ACTIVE", "2026-12-04 09:00:00");

    // When
    ResultActions result = getMembers(1, 10, "OWNER");

    // Then
    result.andExpect(status().isOk());
    assertThat(idsOf(dataOf(result))).containsExactly(1L, 2L, 3L, 8L, 9L);
  }

  // 6
  @Test
  void 한_줄은_id_name_role_joinedAt_넷뿐이고_joinedAt은_KST_오프셋이다() throws Exception {
    // Given 1번과 같은 상황

    // When
    ResultActions result = getMembers(1, 10, "OWNER");

    // Then
    result.andExpect(status().isOk());
    JsonNode first = dataOf(result).get(0);
    List<String> keys = new ArrayList<>();
    first.fieldNames().forEachRemaining(keys::add);
    assertThat(keys).containsExactlyInAnyOrder("id", "name", "role", "joinedAt");
    assertThat(first.get("joinedAt").asText()).isEqualTo("2026-12-03T09:00:00+09:00");
  }

  // 7
  @Test
  void 개인_회원이_부르면_403_FORBIDDEN이다() throws Exception {
    // Given 개인 회원(OWNER, PERSONAL)

    // When
    ResultActions result = getMembers(4, 11, "OWNER");

    // Then
    result.andExpect(status().isForbidden()).andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
  }

  // 8
  @Test
  void Access_없이_부르면_401이다() throws Exception {
    // Given / When
    ResultActions result = mockMvc.perform(get(PATH));

    // Then
    result
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
  }
}
