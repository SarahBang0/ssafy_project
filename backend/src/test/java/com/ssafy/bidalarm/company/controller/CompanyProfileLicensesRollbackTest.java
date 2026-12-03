package com.ssafy.bidalarm.company.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.company.mapper.CompanyProfileMapper;
import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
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

/** FR-USER-03.8 저장 중 실패하면 회사 4칸과 면허가 모두 되돌려지는지. 가짜 매퍼는 진짜에 위임한다. */
@SpringBootTest
@AutoConfigureMockMvc
class CompanyProfileLicensesRollbackTest {

  /** 이 이름의 메서드가 failingCall번째 불릴 때 예외를 던진다. 테스트마다 바꾼다. */
  static volatile String failingMethod;

  static volatile int failingCall;
  static volatile RuntimeException failure;
  static final AtomicInteger calls = new AtomicInteger();

  @TestConfiguration
  static class FailingMapperConfig {
    @Bean
    @Primary
    CompanyProfileMapper failingProfileMapper(
        @Qualifier("companyProfileMapper") CompanyProfileMapper real) {
      return (CompanyProfileMapper)
          Proxy.newProxyInstance(
              CompanyProfileMapper.class.getClassLoader(),
              new Class<?>[] {CompanyProfileMapper.class},
              (proxy, method, args) -> {
                if (method.getName().equals(failingMethod)
                    && calls.incrementAndGet() == failingCall) {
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
    calls.set(0);
    jdbc.update(
        "INSERT INTO company (id, name, business_no, region, industry) VALUES (10, '가나다건설',"
            + " '1111111111', '부산광역시', '설비 공사')");
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (1, 10, 'kim@a.com', ?, '김철수', 'OWNER', 'ACTIVE')",
        passwordEncoder.encode("abcd1234"));
    jdbc.update(
        "INSERT INTO company_license (id, company_id, license_code, license_name)"
            + " VALUES (301, 10, '0005', '조경공사업')");
    jdbc.update(
        "INSERT INTO company_license (id, company_id, license_code, license_name)"
            + " VALUES (302, 10, '0037', '전기공사업')");
  }

  @AfterEach
  void tearDown() {
    failingMethod = null;
    failingCall = 0;
    failure = null;
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM company_license");
    jdbc.update("DELETE FROM refresh_token");
    jdbc.update("DELETE FROM member");
    jdbc.update("DELETE FROM company");
  }

  /** 4칸은 이전과 모두 다른 값, 면허는 둘이라 첫째는 들어가고 둘째에서 실패하게 할 수 있다. */
  private ResultActions putBody1() throws Exception {
    String token = accessTokenProvider.issue(1, 10, "OWNER").token();
    String body =
        "{\"name\":\"새이름건설\",\"businessNo\":\"123-45-67890\",\"region\":\"경기도 수원시\","
            + "\"industry\":\"소프트웨어 개발\","
            + "\"licenses\":[{\"code\":\"1468\"},{\"code\":\"0036\"}]}";
    return mockMvc.perform(
        put("/api/companies/me")
            .header("Authorization", "Bearer " + token)
            .contentType(MediaType.APPLICATION_JSON)
            .content(body));
  }

  private void 회사_10은_처음_값_그대로() {
    Map<String, Object> row =
        jdbc.queryForMap("SELECT name, business_no, region, industry FROM company WHERE id = 10");
    assertThat(row.get("NAME")).isEqualTo("가나다건설");
    assertThat(row.get("BUSINESS_NO")).isEqualTo("1111111111");
    assertThat(row.get("REGION")).isEqualTo("부산광역시");
    assertThat(row.get("INDUSTRY")).isEqualTo("설비 공사");
    List<String> licenses =
        jdbc.queryForList(
            "SELECT license_code || '|' || license_name FROM company_license WHERE company_id = 10"
                + " ORDER BY id",
            String.class);
    assertThat(licenses).containsExactly("0005|조경공사업", "0037|전기공사업");
  }

  // 7
  @Test
  void 면허_넣기가_둘째에서_실패하면_500이고_회사_4칸과_면허_모두_이전_값이다() throws Exception {
    // Given 첫 면허는 들어가고 둘째 insertLicense에서 예외인 매퍼
    failingMethod = "insertLicense";
    failingCall = 2;
    failure = new RuntimeException("insertLicense 실패 흉내");

    // When
    ResultActions result = putBody1();

    // Then
    result
        .andExpect(status().isInternalServerError())
        .andExpect(jsonPath("$.error.code").value("INTERNAL_ERROR"));
    회사_10은_처음_값_그대로();
  }

  // 8
  @Test
  void 면허_넣기에서_중복_키_오류면_400이고_회사_4칸과_면허_모두_이전_값이다() throws Exception {
    // Given 첫 면허는 들어가고 둘째 insertLicense가 DuplicateKeyException인 매퍼
    failingMethod = "insertLicense";
    failingCall = 2;
    failure = new DuplicateKeyException("uk_company_license 흉내");

    // When
    ResultActions result = putBody1();

    // Then
    result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"))
        .andExpect(jsonPath("$.error.message").value("같은 면허가 들어 있어요"));
    회사_10은_처음_값_그대로();
  }
}
