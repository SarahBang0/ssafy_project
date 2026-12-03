package com.ssafy.bidalarm.member.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.member.mapper.MemberMapper;
import com.ssafy.bidalarm.member.service.PasswordResetTokenService;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** FR-USER-08.5 Refresh 삭제가 실패하면 비밀번호 저장·토큰 삭제도 함께 되돌려지는지. 고정 시계 2026-12-03 12:00 KST. */
@SpringBootTest
@AutoConfigureMockMvc
class PasswordResetConfirmRollbackTest {

  /** 저장 단계까지 갔는지 보려고 적어 두는 매퍼 호출 순서. */
  private static final List<String> CALLS = new CopyOnWriteArrayList<>();

  @TestConfiguration
  static class FailingDeleteConfig {
    @Bean
    @Primary
    Clock fixedClock() {
      return Clock.fixed(Instant.parse("2026-12-03T03:00:00Z"), ZoneId.of("Asia/Seoul"));
    }

    /** deleteRefreshTokensByMember만 예외, 나머지는 MyBatis가 만든 원래 매퍼에게 위임한다. */
    @Bean
    @Primary
    MemberMapper failingMemberMapper(@Qualifier("memberMapper") MemberMapper real) {
      return (MemberMapper)
          Proxy.newProxyInstance(
              MemberMapper.class.getClassLoader(),
              new Class<?>[] {MemberMapper.class},
              (proxy, method, args) -> {
                if (method.getName().equals("updatePasswordHash")
                    || method.getName().equals("deleteRefreshTokensByMember")) {
                  CALLS.add(method.getName());
                }
                if (method.getName().equals("deleteRefreshTokensByMember")) {
                  throw new RuntimeException("deleteRefreshTokensByMember 실패 흉내");
                }
                try {
                  return method.invoke(real, args);
                } catch (InvocationTargetException e) {
                  throw e.getCause();
                }
              });
    }
  }

  @Autowired MockMvc mockMvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired PasswordEncoder passwordEncoder;
  @Autowired PasswordResetTokenService tokenService;

  private String originalHash;

  @BeforeEach
  void setUp() {
    clean();
    CALLS.clear();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (1, 10, 'kim@a.com', ?, '김철수', 'OWNER', 'ACTIVE')",
        passwordEncoder.encode("abcd1234"));
    for (String hash : new String[] {"hash-a", "hash-b"}) {
      jdbc.update(
          "INSERT INTO refresh_token (member_id, token_hash, expires_at) VALUES (1, ?, ?)",
          hash,
          LocalDateTime.of(2026, 12, 10, 10, 0, 0));
    }
    originalHash = dbHash();
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM password_reset_token");
    jdbc.update("DELETE FROM refresh_token");
    jdbc.update("DELETE FROM member");
    jdbc.update("DELETE FROM company");
  }

  private String dbHash() {
    return jdbc.queryForObject("SELECT password_hash FROM member WHERE id = 1", String.class);
  }

  // 9
  @Test
  void Refresh_삭제가_실패하면_500이고_비밀번호와_토큰_행과_Refresh가_그대로다() throws Exception {
    // Given deleteRefreshTokensByMember만 예외인 매퍼, 김철수의 유효한 토큰과 Refresh 행 2개
    String token = tokenService.issue(1L);

    // When
    ResultActions result =
        mockMvc.perform(
            post("/api/auth/password-reset/confirm")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\":\"" + token + "\",\"newPassword\":\"newpass99\"}"));

    // Then
    result
        .andExpect(status().isInternalServerError())
        .andExpect(jsonPath("$.error.code").value("INTERNAL_ERROR"));
    // 비밀번호를 바꾼 뒤 Refresh 삭제에서 실패한 것이어야 롤백을 확인한 것이다
    assertThat(CALLS).containsExactly("updatePasswordHash", "deleteRefreshTokensByMember");
    assertThat(dbHash()).isEqualTo(originalHash);
    assertThat(tokenService.findMemberId(token)).contains(1L);
    List<String> hashes =
        jdbc.queryForList(
            "SELECT token_hash FROM refresh_token WHERE member_id = 1 ORDER BY token_hash",
            String.class);
    assertThat(hashes).containsExactly("hash-a", "hash-b");
  }
}
