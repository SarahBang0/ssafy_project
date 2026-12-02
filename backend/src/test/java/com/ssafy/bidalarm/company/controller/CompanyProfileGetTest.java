package com.ssafy.bidalarm.company.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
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

/** FR-USER-03.2 회사 프로필 조회 API. H2 + 고정 시계(KST 2026-12-01 10:00). */
@SpringBootTest
@AutoConfigureMockMvc
class CompanyProfileGetTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String PATH = "/api/companies/me";

  @TestConfiguration
  static class TestBeans {
    @Bean
    @Primary
    Clock fixedClock() {
      return Clock.fixed(Instant.parse("2026-12-01T01:00:00Z"), KST);
    }
  }

  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired JdbcTemplate jdbc;
  @Autowired AccessTokenProvider accessTokenProvider;
  @Autowired PasswordEncoder passwordEncoder;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update(
        "INSERT INTO company (id, name, business_no, region, industry)"
            + " VALUES (10, '가나다건설', '1234567890', '경기도 수원시', '소프트웨어 개발')");
    jdbc.update(
        "INSERT INTO company (id, name, business_no, region, industry)"
            + " VALUES (20, '라마바설비', '9876543210', '부산광역시', '설비 공사')");
    insertMember(1, 10, "kim@a.com", "김철수", "OWNER", "ACTIVE");
    insertMember(2, 20, "lee@b.com", "이영희", "OWNER", "ACTIVE");
    insertMember(3, 10, "gone@a.com", "탈퇴자", "OWNER", "INACTIVE");
    insertMember(4, 10, "park@a.com", "박구성", "MEMBER", "ACTIVE");
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM company_keyword");
    jdbc.update("DELETE FROM company_category");
    jdbc.update("DELETE FROM refresh_token");
    jdbc.update("DELETE FROM member");
    jdbc.update("DELETE FROM company");
  }

  private void insertMember(
      long id, long companyId, String email, String name, String role, String status) {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (?, ?, ?, ?, ?, ?, ?)",
        id,
        companyId,
        email,
        passwordEncoder.encode("abcd1234"),
        name,
        role,
        status);
  }

  private String access(long memberId, long companyId) {
    return accessTokenProvider.issue(memberId, companyId, "OWNER").token();
  }

  private ResultActions profile(String accessToken) throws Exception {
    return mockMvc.perform(get(PATH).header("Authorization", "Bearer " + accessToken));
  }

  private void 응답은_401_UNAUTHORIZED(ResultActions r) throws Exception {
    r.andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
  }

  // 1
  @Test
  void 값이_모두_있는_회사의_대표가_조회하면_200이고_data는_6개_키로_값_그대로_온다() throws Exception {
    // Given 김철수(회사 10)의 Access
    String token = access(1, 10);

    // When
    ResultActions result = profile(token);

    // Then
    result.andExpect(status().isOk());
    String json = result.andReturn().getResponse().getContentAsString();
    JsonNode data = objectMapper.readTree(json).path("data");
    List<String> keys = new ArrayList<>();
    data.fieldNames().forEachRemaining(keys::add);
    assertThat(keys)
        .containsExactlyInAnyOrder("id", "name", "businessNo", "region", "industry", "licenses");
    assertThat(data.path("id").asLong()).isEqualTo(10L);
    assertThat(data.path("name").asText()).isEqualTo("가나다건설");
    assertThat(data.path("businessNo").asText()).isEqualTo("1234567890");
    assertThat(data.path("region").asText()).isEqualTo("경기도 수원시");
    assertThat(data.path("industry").asText()).isEqualTo("소프트웨어 개발");
    assertThat(data.path("licenses").isArray()).isTrue();
    assertThat(data.path("licenses")).isEmpty();
  }

  // 2
  @Test
  void 방금_가입한_회사는_세_칸이_null이고_licenses는_빈_배열이다() throws Exception {
    // Given 실제 가입 API로 만든 회사
    Map<String, String> map = new LinkedHashMap<>();
    map.put("email", "new@b.com");
    map.put("password", "abcd1234");
    map.put("name", "홍길동");
    map.put("companyName", "신규건설");
    ResultActions signup =
        mockMvc.perform(
            post("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(map)));
    signup.andExpect(status().isCreated());
    JsonNode member =
        objectMapper
            .readTree(signup.andReturn().getResponse().getContentAsString())
            .at("/data/member");
    String token = access(member.path("id").asLong(), member.path("companyId").asLong());

    // When
    ResultActions result = profile(token);

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.id").value(member.path("companyId").asLong()))
        .andExpect(jsonPath("$.data.name").value("신규건설"))
        .andExpect(jsonPath("$.data.businessNo").value(Matchers.nullValue()))
        .andExpect(jsonPath("$.data.region").value(Matchers.nullValue()))
        .andExpect(jsonPath("$.data.industry").value(Matchers.nullValue()))
        .andExpect(jsonPath("$.data.licenses").isEmpty());
    String json = result.andReturn().getResponse().getContentAsString();
    JsonNode data = objectMapper.readTree(json).path("data");
    assertThat(data.has("businessNo")).isTrue();
    assertThat(data.has("region")).isTrue();
    assertThat(data.has("industry")).isTrue();
  }

  // 3
  @Test
  void 목록에_없는_지역이_저장돼_있어도_그대로_온다() throws Exception {
    // Given 회사 10의 region이 목록에 없는 값
    jdbc.update("UPDATE company SET region = '광주광역시' WHERE id = 10");
    String token = access(1, 10);

    // When
    ResultActions result = profile(token);

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.data.region").value("광주광역시"));
  }

  // 4
  @Test
  void 같은_회사의_구성원은_우리_회사_값을_받고_다른_회사_값은_섞이지_않는다() throws Exception {
    // Given 박구성(MEMBER, 회사 10)의 Access. 회사 20도 있다
    String token = access(4, 10);

    // When
    ResultActions result = profile(token);

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.id").value(10))
        .andExpect(jsonPath("$.data.name").value("가나다건설"))
        .andExpect(jsonPath("$.data.businessNo").value("1234567890"))
        .andExpect(jsonPath("$.data.region").value("경기도 수원시"))
        .andExpect(jsonPath("$.data.industry").value("소프트웨어 개발"));
  }

  // 5 (회귀 보호)
  @Test
  void Access가_없으면_401이다() throws Exception {
    // When / Then
    응답은_401_UNAUTHORIZED(mockMvc.perform(get(PATH)));
  }

  // 6-1
  @Test
  void INACTIVE_회원이면_401이다() throws Exception {
    // Given 탈퇴(INACTIVE) 회원 3의 유효한 Access
    String token = access(3, 10);

    // When / Then
    응답은_401_UNAUTHORIZED(profile(token));
  }

  // 6-2
  @Test
  void 회원이_DB에_없으면_401이다() throws Exception {
    // Given 회원 999는 없음
    String token = access(999, 10);

    // When / Then
    응답은_401_UNAUTHORIZED(profile(token));
  }
}
