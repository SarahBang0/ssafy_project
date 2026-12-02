package com.ssafy.bidalarm.company.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.company.mapper.CompanyConditionMapper;
import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Map;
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
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** FR-USER-04.4 저장 중 실패하면 전부 되돌려지는지. 가짜 매퍼는 진짜에 위임한다. */
@SpringBootTest
@AutoConfigureMockMvc
class CompanyConditionsPutRollbackTest {

  /** 이 문자열과 같은 이름의 메서드만 예외를 던진다. 테스트마다 바꾼다. */
  static volatile String failingMethod;

  static volatile RuntimeException failure;

  @TestConfiguration
  static class FailingMapperConfig {
    @Bean
    @Primary
    CompanyConditionMapper failingConditionMapper(
        @Qualifier("companyConditionMapper") CompanyConditionMapper real) {
      return (CompanyConditionMapper)
          Proxy.newProxyInstance(
              CompanyConditionMapper.class.getClassLoader(),
              new Class<?>[] {CompanyConditionMapper.class},
              (proxy, method, args) -> {
                if (method.getName().equals(failingMethod)) {
                  throw failure;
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
  @Autowired AccessTokenProvider accessTokenProvider;
  @Autowired PasswordEncoder passwordEncoder;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update(
        "INSERT INTO company (id, name, budget_min, budget_max, negotiation_only)"
            + " VALUES (10, '가나다건설', 10000000, 9000000000, TRUE)");
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (1, 10, 'kim@a.com', ?, '김철수', 'OWNER', 'ACTIVE')",
        passwordEncoder.encode("abcd1234"));
    insertKeyword(101, "INCLUDE", "클라우드");
    insertKeyword(102, "INCLUDE", "AI");
    insertKeyword(103, "EXCLUDE", "유지보수");
    insertCategory(201, "정보통신");
    insertCategory(202, "소프트웨어");
  }

  @AfterEach
  void tearDown() {
    failingMethod = null;
    failure = null;
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM company_keyword");
    jdbc.update("DELETE FROM company_category");
    jdbc.update("DELETE FROM refresh_token");
    jdbc.update("DELETE FROM member");
    jdbc.update("DELETE FROM company");
  }

  private void insertKeyword(long id, String type, String keyword) {
    jdbc.update(
        "INSERT INTO company_keyword (id, company_id, type, keyword) VALUES (?, 10, ?, ?)",
        id,
        type,
        keyword);
  }

  private void insertCategory(long id, String name) {
    jdbc.update(
        "INSERT INTO company_category (id, company_id, category_name) VALUES (?, 10, ?)", id, name);
  }

  private ResultActions putBody1() throws Exception {
    String token = accessTokenProvider.issue(1, 10, "OWNER").token();
    String body =
        "{\"includeKeywords\":[\"보안\",\"클라우드\"],\"excludeKeywords\":[\"청소\"],"
            + "\"budgetMin\":0,\"budgetMax\":5000,\"categories\":[\"건설\"],"
            + "\"negotiationOnly\":false}";
    return mockMvc.perform(
        put("/api/companies/me/conditions")
            .header("Authorization", "Bearer " + token)
            .contentType(MediaType.APPLICATION_JSON)
            .content(body));
  }

  private List<String> keywords(String type) {
    return jdbc.queryForList(
        "SELECT keyword FROM company_keyword WHERE company_id = 10 AND type = ? ORDER BY id",
        String.class,
        type);
  }

  private void 회사_10은_처음_값_그대로() {
    assertThat(keywords("INCLUDE")).containsExactly("클라우드", "AI");
    assertThat(keywords("EXCLUDE")).containsExactly("유지보수");
    assertThat(
            jdbc.queryForList(
                "SELECT category_name FROM company_category WHERE company_id = 10 ORDER BY id",
                String.class))
        .containsExactly("정보통신", "소프트웨어");
    Map<String, Object> row =
        jdbc.queryForMap(
            "SELECT budget_min, budget_max, negotiation_only FROM company WHERE id = 10");
    assertThat(((Number) row.get("BUDGET_MIN")).longValue()).isEqualTo(10000000L);
    assertThat(((Number) row.get("BUDGET_MAX")).longValue()).isEqualTo(9000000000L);
    assertThat(row.get("NEGOTIATION_ONLY")).isEqualTo(true);
  }

  // 8
  @Test
  void 분류_넣기가_실패하면_500이고_예산_협상_키워드_분류_모두_이전_값이다() throws Exception {
    // Given insertCategory만 예외인 매퍼
    failingMethod = "insertCategory";
    failure = new RuntimeException("insertCategory 실패 흉내");

    // When
    ResultActions result = putBody1();

    // Then
    result
        .andExpect(status().isInternalServerError())
        .andExpect(jsonPath("$.error.code").value("INTERNAL_ERROR"));
    회사_10은_처음_값_그대로();
  }

  // 9
  @Test
  void 키워드_넣기에서_중복_키_오류면_400이고_이전_값이다() throws Exception {
    // Given insertKeyword가 DuplicateKeyException을 던지는 매퍼
    failingMethod = "insertKeyword";
    failure = new DuplicateKeyException("uk_company_keyword 흉내");

    // When
    ResultActions result = putBody1();

    // Then
    result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"))
        .andExpect(jsonPath("$.error.message").value("같은 키워드가 들어 있어요"));
    회사_10은_처음_값_그대로();
  }
}
