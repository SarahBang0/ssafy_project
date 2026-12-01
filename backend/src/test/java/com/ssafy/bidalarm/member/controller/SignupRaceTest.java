package com.ssafy.bidalarm.member.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.member.mapper.MemberMapper;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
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
import org.springframework.test.web.servlet.MockMvc;

/** FR-USER-01.3 동시 가입 흉내. 중복 조회가 늘 없음이라 UK 위반이 INSERT에서 터질 때 409이고 회사 행도 롤백되는지. */
@SpringBootTest
@AutoConfigureMockMvc
class SignupRaceTest {

  @TestConfiguration
  static class RacingMapperConfig {
    /** existsByEmail만 늘 false, 나머지는 MyBatis가 만든 원래 매퍼에게 위임한다. */
    @Bean
    @Primary
    MemberMapper racingMemberMapper(@Qualifier("memberMapper") MemberMapper real) {
      return (MemberMapper)
          Proxy.newProxyInstance(
              MemberMapper.class.getClassLoader(),
              new Class<?>[] {MemberMapper.class},
              (proxy, method, args) -> {
                if (method.getName().equals("existsByEmail")) {
                  return false;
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

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (1, 10, 'a@b.com', 'unused-hash', '홍길동', 'OWNER', 'ACTIVE')");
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

  // 7
  @Test
  void 중복_조회를_통과해도_UK_위반이면_409이고_회사_행이_롤백된다() throws Exception {
    // Given 중복 조회가 늘 없음인 매퍼 + 이미 있는 이메일

    // When
    var result =
        mockMvc.perform(
            post("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"email\":\"a@b.com\",\"password\":\"abcd1234\","
                        + "\"name\":\"새사람\",\"companyName\":\"새건설\"}"));

    // Then
    result
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error.code").value("EMAIL_ALREADY_EXISTS"));
    assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM company", Integer.class)).isEqualTo(1);
    assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM member", Integer.class)).isEqualTo(1);
  }
}
