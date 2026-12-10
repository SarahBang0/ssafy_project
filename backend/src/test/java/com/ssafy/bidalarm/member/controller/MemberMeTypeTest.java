package com.ssafy.bidalarm.member.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import org.springframework.test.web.servlet.ResultActions;

/** FR-USER-07.1 내 정보의 memberType. H2 + 고정 시계(KST 2026-12-10 10:00). */
@SpringBootTest
@AutoConfigureMockMvc
class MemberMeTypeTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");

  @TestConfiguration
  static class TestBeans {
    @Bean
    @Primary
    Clock fixedClock() {
      return Clock.fixed(Instant.parse("2026-12-10T01:00:00Z"), KST);
    }
  }

  @Autowired MockMvc mockMvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired AccessTokenProvider accessTokenProvider;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    jdbc.update("INSERT INTO company (id, name) VALUES (20, '홍길동 개인')");
    // 기존 회원: member_type을 주지 않고 넣는다
    jdbc.update(
        "INSERT INTO member (id, company_id, email, name, role, status)"
            + " VALUES (1, 10, 'kim@a.com', '김철수', 'OWNER', 'ACTIVE')");
    jdbc.update(
        "INSERT INTO member (id, company_id, email, name, role, status, member_type)"
            + " VALUES (2, 20, 'hong@b.com', '홍길동', 'OWNER', 'ACTIVE', 'PERSONAL')");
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

  private ResultActions me(long memberId, long companyId) throws Exception {
    String token = accessTokenProvider.issue(memberId, companyId, "OWNER").token();
    return mockMvc.perform(get("/api/members/me").header("Authorization", "Bearer " + token));
  }

  // 5
  @Test
  void PERSONAL_회원의_내_정보에_memberType_PERSONAL이_온다() throws Exception {
    // When
    ResultActions result = me(2, 20);

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.data.memberType").value("PERSONAL"));
  }

  // 6
  @Test
  void 기존_회원의_내_정보는_memberType_COMPANY이고_다른_칸은_그대로다() throws Exception {
    // When
    ResultActions result = me(1, 10);

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.memberType").value("COMPANY"))
        .andExpect(jsonPath("$.data.id").value(1))
        .andExpect(jsonPath("$.data.name").value("김철수"))
        .andExpect(jsonPath("$.data.email").value("kim@a.com"))
        .andExpect(jsonPath("$.data.role").value("OWNER"))
        .andExpect(jsonPath("$.data.companyId").value(10))
        .andExpect(jsonPath("$.data.companyName").value("가나다건설"))
        .andExpect(jsonPath("$.data.admin").value(false))
        .andExpect(jsonPath("$.data.hasPassword").value(false));
  }
}
