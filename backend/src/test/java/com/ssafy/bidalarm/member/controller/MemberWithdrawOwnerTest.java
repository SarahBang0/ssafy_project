package com.ssafy.bidalarm.member.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;

import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import com.ssafy.bidalarm.global.auth.RefreshTokenProvider;
import java.time.LocalDateTime;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** FR-USER-07.5 구성원이 있는 대표는 탈퇴 막기. DELETE /api/members/me. H2. */
@SpringBootTest
@AutoConfigureMockMvc
class MemberWithdrawOwnerTest {

  private static final String PASSWORD = "abcd1234";
  private static final LocalDateTime FUTURE = LocalDateTime.of(2099, 12, 10, 10, 0, 0);

  @Autowired MockMvc mockMvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired AccessTokenProvider accessTokenProvider;
  @Autowired RefreshTokenProvider refreshTokenProvider;
  @Autowired PasswordEncoder passwordEncoder;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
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

  private void insertMember(long id, String role, String status, String memberType) {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status,"
            + " member_type) VALUES (?, 10, ?, ?, ?, ?, ?, ?)",
        id,
        "m" + id + "@a.com",
        passwordEncoder.encode(PASSWORD),
        "회원" + id,
        role,
        status,
        memberType);
  }

  private void insertRefresh(long memberId, String raw) {
    jdbc.update(
        "INSERT INTO refresh_token (member_id, token_hash, expires_at) VALUES (?, ?, ?)",
        memberId,
        refreshTokenProvider.hash(raw),
        FUTURE);
  }

  private MvcResult withdraw(long memberId, String role, String password) throws Exception {
    String token = accessTokenProvider.issue(memberId, 10, role).token();
    return mockMvc
        .perform(
            delete("/api/members/me")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"password\":\"" + password + "\"}"))
        .andReturn();
  }

  private String statusOf(long id) {
    return jdbc.queryForObject("SELECT status FROM member WHERE id = ?", String.class, id);
  }

  private int rows(long id) {
    return jdbc.queryForObject(
        "SELECT COUNT(*) FROM refresh_token WHERE member_id = ?", Integer.class, id);
  }

  private void 대표와_ACTIVE_구성원_1명을_만든다() {
    insertMember(1, "OWNER", "ACTIVE", "COMPANY");
    insertMember(2, "MEMBER", "ACTIVE", "COMPANY");
    insertRefresh(1, "raw-a");
    insertRefresh(1, "raw-b");
  }

  // 1
  @Test
  void ACTIVE_구성원이_있는_대표가_탈퇴하면_409이고_그대로다() throws Exception {
    // Given
    대표와_ACTIVE_구성원_1명을_만든다();

    // When
    MvcResult result = withdraw(1, "OWNER", PASSWORD);

    // Then
    assertThat(result.getResponse().getStatus()).isEqualTo(409);
    assertThat(result.getResponse().getContentAsString())
        .contains("OWNER_HAS_MEMBERS")
        .contains("구성원이 있는 대표는 탈퇴할 수 없어요");
    assertThat(statusOf(1)).isEqualTo("ACTIVE");
    assertThat(rows(1)).isEqualTo(2);
    assertThat(result.getResponse().getHeader("Set-Cookie")).isNull();
  }

  // 2
  @Test
  void 구성원이_있는_대표가_틀린_비밀번호면_409가_아니라_비밀번호_오류다() throws Exception {
    // Given
    대표와_ACTIVE_구성원_1명을_만든다();

    // When
    MvcResult result = withdraw(1, "OWNER", "abcd1235");

    // Then
    assertThat(result.getResponse().getStatus()).isEqualTo(400);
    assertThat(result.getResponse().getContentAsString()).contains("INVALID_CURRENT_PASSWORD");
    assertThat(statusOf(1)).isEqualTo("ACTIVE");
  }

  // 3 (회귀 보호)
  @Test
  void 구성원이_모두_INACTIVE이면_대표는_탈퇴된다() throws Exception {
    // Given
    insertMember(1, "OWNER", "ACTIVE", "COMPANY");
    insertMember(2, "MEMBER", "INACTIVE", "COMPANY");

    // When
    MvcResult result = withdraw(1, "OWNER", PASSWORD);

    // Then
    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    assertThat(statusOf(1)).isEqualTo("INACTIVE");
  }

  // 4 (회귀 보호)
  @Test
  void 구성원_없는_기업_대표는_탈퇴된다() throws Exception {
    // Given
    insertMember(1, "OWNER", "ACTIVE", "COMPANY");

    // When
    MvcResult result = withdraw(1, "OWNER", PASSWORD);

    // Then
    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    assertThat(statusOf(1)).isEqualTo("INACTIVE");
  }

  // 4 (회귀 보호)
  @Test
  void 개인_회원은_탈퇴된다() throws Exception {
    // Given
    insertMember(1, "OWNER", "ACTIVE", "PERSONAL");

    // When
    MvcResult result = withdraw(1, "OWNER", PASSWORD);

    // Then
    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    assertThat(statusOf(1)).isEqualTo("INACTIVE");
  }

  // 5 (회귀 보호)
  @Test
  void 대표가_ACTIVE인_회사의_구성원은_탈퇴된다() throws Exception {
    // Given
    insertMember(1, "OWNER", "ACTIVE", "COMPANY");
    insertMember(2, "MEMBER", "ACTIVE", "COMPANY");

    // When
    MvcResult result = withdraw(2, "MEMBER", PASSWORD);

    // Then
    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    assertThat(statusOf(2)).isEqualTo("INACTIVE");
    assertThat(statusOf(1)).isEqualTo("ACTIVE");
  }
}
