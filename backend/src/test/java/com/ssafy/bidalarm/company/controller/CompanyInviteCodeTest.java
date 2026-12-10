package com.ssafy.bidalarm.company.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.company.service.InviteCodeGenerator;
import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** FR-USER-07.2 대표의 초대 코드 보기·재발급 (케이스 1·2·4~7·9~11). 생성기는 순서를 지정한 가짜. */
@SpringBootTest
@AutoConfigureMockMvc
class CompanyInviteCodeTest {

  private static final String PATH = "/api/companies/me/invite-code";

  @Autowired MockMvc mockMvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired AccessTokenProvider accessTokenProvider;
  @Autowired PasswordEncoder passwordEncoder;
  @MockitoBean InviteCodeGenerator generator;

  @BeforeEach
  void setUp() {
    clean();
    // 회사 10: 대표 1(COMPANY) · 구성원 2, 회사 11: 개인 회원 3, 회사 20: 다른 회사(코드 AAAAAAAA)
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    jdbc.update("INSERT INTO company (id, name) VALUES (11, '개인')");
    jdbc.update("INSERT INTO company (id, name, invite_code) VALUES (20, '다른회사', 'AAAAAAAA')");
    insertMember(1, 10, "owner@a.com", "OWNER", "COMPANY");
    insertMember(2, 10, "member@a.com", "MEMBER", "COMPANY");
    insertMember(3, 11, "solo@a.com", "OWNER", "PERSONAL");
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

  private void insertMember(long id, long companyId, String email, String role, String type) {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status, member_type)"
            + " VALUES (?, ?, ?, ?, '이름', ?, 'ACTIVE', ?)",
        id,
        companyId,
        email,
        passwordEncoder.encode("abcd1234"),
        role,
        type);
  }

  private String access(long memberId, long companyId) {
    return accessTokenProvider.issue(memberId, companyId, "OWNER").token();
  }

  private ResultActions getCode(long memberId, long companyId) throws Exception {
    return mockMvc.perform(
        get(PATH).header("Authorization", "Bearer " + access(memberId, companyId)));
  }

  private ResultActions postCode(long memberId, long companyId) throws Exception {
    return mockMvc.perform(
        post(PATH).header("Authorization", "Bearer " + access(memberId, companyId)));
  }

  private String savedCode(long companyId) {
    return jdbc.queryForObject(
        "SELECT invite_code FROM company WHERE id = ?", String.class, companyId);
  }

  private void 코드는_저장되지_않았다(long companyId) {
    assertThat(savedCode(companyId)).isNull();
  }

  // 1
  @Test
  void 코드_없는_대표가_GET하면_8자_코드를_받고_DB에_저장된다() throws Exception {
    // Given
    when(generator.next()).thenReturn("ABCD2345");

    // When
    ResultActions result = getCode(1, 10);

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.inviteCode").value("ABCD2345"));
    assertThat(savedCode(10)).isEqualTo("ABCD2345");
  }

  // 2
  @Test
  void 같은_대표가_GET을_두_번_하면_같은_코드가_온다() throws Exception {
    // Given 처음 부르면 다음 값이 달라진다
    when(generator.next()).thenReturn("ABCD2345", "EFGH6789");

    // When
    getCode(1, 10).andExpect(status().isOk());
    ResultActions second = getCode(1, 10);

    // Then
    second.andExpect(status().isOk()).andExpect(jsonPath("$.data.inviteCode").value("ABCD2345"));
    assertThat(savedCode(10)).isEqualTo("ABCD2345");
  }

  // 4
  @Test
  void 코드_있는_대표가_POST하면_새_코드가_오고_DB_값이_바뀐다() throws Exception {
    // Given
    jdbc.update("UPDATE company SET invite_code = 'OLDCODE2' WHERE id = 10");
    when(generator.next()).thenReturn("NEWCODE3");

    // When
    ResultActions result = postCode(1, 10);

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.data.inviteCode").value("NEWCODE3"));
    assertThat(savedCode(10)).isEqualTo("NEWCODE3");
  }

  // 5
  @Test
  void 코드_없는_대표가_POST하면_새_코드가_오고_저장된다() throws Exception {
    // Given
    when(generator.next()).thenReturn("NEWCODE3");

    // When
    ResultActions result = postCode(1, 10);

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.data.inviteCode").value("NEWCODE3"));
    assertThat(savedCode(10)).isEqualTo("NEWCODE3");
  }

  // 6
  @Test
  void 뽑은_코드가_다른_회사_코드와_겹치면_다시_뽑아_두_번째_값으로_저장한다() throws Exception {
    // Given 첫 값이 회사 20의 코드와 같다
    when(generator.next()).thenReturn("AAAAAAAA", "BBBBBBBB");

    // When
    ResultActions result = getCode(1, 10);

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.data.inviteCode").value("BBBBBBBB"));
    assertThat(savedCode(10)).isEqualTo("BBBBBBBB");
  }

  // 7
  @Test
  void 뽑은_코드가_5번_연속_겹치면_500이고_저장된_값은_그대로다() throws Exception {
    // Given 이미 코드가 있는 대표, 생성기는 늘 회사 20의 코드를 냄
    jdbc.update("UPDATE company SET invite_code = 'OLDCODE2' WHERE id = 10");
    when(generator.next()).thenReturn("AAAAAAAA");

    // When
    ResultActions result = postCode(1, 10);

    // Then
    result.andExpect(status().isInternalServerError());
    verify(generator, times(5)).next();
    assertThat(savedCode(10)).isEqualTo("OLDCODE2");
  }

  // 9
  @Test
  void 구성원이_GET하면_403이고_코드는_안_생긴다() throws Exception {
    // Given
    when(generator.next()).thenReturn("ABCD2345");

    // When
    ResultActions result = getCode(2, 10);

    // Then
    result.andExpect(status().isForbidden()).andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
    코드는_저장되지_않았다(10);
  }

  // 9
  @Test
  void 구성원이_POST하면_403이고_코드는_안_생긴다() throws Exception {
    // Given
    when(generator.next()).thenReturn("ABCD2345");

    // When
    ResultActions result = postCode(2, 10);

    // Then
    result.andExpect(status().isForbidden()).andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
    코드는_저장되지_않았다(10);
  }

  // 10
  @Test
  void 개인_회원이_GET하면_403이고_코드는_안_생긴다() throws Exception {
    // Given 개인 회원(OWNER, PERSONAL)
    when(generator.next()).thenReturn("ABCD2345");

    // When
    ResultActions result = getCode(3, 11);

    // Then
    result.andExpect(status().isForbidden()).andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
    코드는_저장되지_않았다(11);
  }

  // 11
  @Test
  void Access_없이_GET하면_401이다() throws Exception {
    // Given / When
    ResultActions result = mockMvc.perform(get(PATH));

    // Then
    result
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
  }

  // 11
  @Test
  void Access_없이_POST하면_401이다() throws Exception {
    // Given / When
    ResultActions result = mockMvc.perform(post(PATH));

    // Then
    result
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
  }
}
