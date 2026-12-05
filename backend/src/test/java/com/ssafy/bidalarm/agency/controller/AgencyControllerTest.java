package com.ssafy.bidalarm.agency.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** FR-REVIEW-01.2 GET /api/agencies/{code} 기관 상세 (선택 인증 D-58). */
@SpringBootTest
@AutoConfigureMockMvc
@Import(AgencyControllerTest.FixedClockConfig.class)
class AgencyControllerTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");

  /** 검사 시각 2026-12-05 10:00 KST. */
  @TestConfiguration
  static class FixedClockConfig {
    @Bean
    @Primary
    Clock fixedClock() {
      return Clock.fixed(Instant.parse("2026-12-05T01:00:00Z"), KST);
    }
  }

  @Autowired MockMvc mockMvc;
  @Autowired DataSource dataSource;
  @Autowired AccessTokenProvider accessTokenProvider;

  @Value("${auth.jwt.secret}")
  String secret;

  JdbcTemplate jdbc;

  @BeforeEach
  void setUp() {
    jdbc = new JdbcTemplate(dataSource);
    jdbc.update("DELETE FROM agency");
  }

  @AfterEach
  void tearDown() {
    jdbc.update("DELETE FROM agency");
  }

  private void 기관(String code, String name) {
    jdbc.update("INSERT INTO agency (code, name) VALUES (?, ?)", code, name);
  }

  private String 유효토큰() {
    return accessTokenProvider.issue(999L, 10L, "OWNER").token();
  }

  /** 09:30 발급 + 30분 = 10:00 정각 만료. 검사 시각 10:00. */
  private String 만료토큰() {
    Clock at0930 = Clock.fixed(Instant.parse("2026-12-05T00:30:00Z"), KST);
    return new AccessTokenProvider(secret, at0930).issue(999L, 10L, "OWNER").token();
  }

  /** 경로는 이미 URL 인코딩된 문자열. authorization이 null이면 헤더 없음. */
  private ResultActions 요청(String encodedPath, String authorization) throws Exception {
    MockHttpServletRequestBuilder request = get(URI.create(encodedPath));
    if (authorization != null) {
      request.header("Authorization", authorization);
    }
    return mockMvc.perform(request);
  }

  private void 기관_없음_404(ResultActions r) throws Exception {
    r.andExpect(status().isNotFound())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("AGENCY_NOT_FOUND"));
  }

  // 1
  @Test
  void 로그인_없이_기관_코드로_부르면_200이고_코드와_이름이_나온다() throws Exception {
    기관("1230000", "가기관");

    요청("/api/agencies/1230000", null)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.agencyCode").value("1230000"))
        .andExpect(jsonPath("$.data.agencyName").value("가기관"))
        .andExpect(jsonPath("$.error").doesNotExist());
  }

  // 2
  @Test
  void 올바른_토큰으로_부르면_로그인_없을_때와_같은_값이_나온다() throws Exception {
    기관("1230000", "가기관");

    요청("/api/agencies/1230000", "Bearer " + 유효토큰())
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.agencyCode").value("1230000"))
        .andExpect(jsonPath("$.data.agencyName").value("가기관"));
  }

  // 3
  @Test
  void 없는_코드면_404_AGENCY_NOT_FOUND이고_메시지가_나온다() throws Exception {
    기관("1230000", "가기관");

    요청("/api/agencies/9999999", null)
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error.code").value("AGENCY_NOT_FOUND"))
        .andExpect(jsonPath("$.error.message").value("기관을 찾을 수 없어요"));
  }

  // 4
  @Test
  void 대소문자가_다른_코드는_404이다() throws Exception {
    기관("ABC", "대문자기관");

    기관_없음_404(요청("/api/agencies/abc", null));
  }

  // 4
  @Test
  void 앞뒤_공백이_붙은_코드는_다듬지_않고_404이다() throws Exception {
    기관("ABC", "대문자기관");

    기관_없음_404(요청("/api/agencies/%20ABC%20", null));
  }

  // 5
  @Test
  void 한글_코드는_500이_아니라_404이다() throws Exception {
    기관("1230000", "가기관");

    기관_없음_404(요청("/api/agencies/%EA%B0%80%EB%82%98", null));
  }

  // 5
  @Test
  void 점이_든_코드도_확장자로_잘리지_않고_404이다() throws Exception {
    기관("1230000", "가기관");

    기관_없음_404(요청("/api/agencies/A.B", null));
  }

  // 6
  @Test
  void 만료된_토큰이면_401이다() throws Exception {
    기관("1230000", "가기관");

    요청("/api/agencies/1230000", "Bearer " + 만료토큰())
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
  }

  // 6
  @Test
  void 잘못된_토큰이면_401이다() throws Exception {
    기관("1230000", "가기관");

    요청("/api/agencies/1230000", "Bearer abc")
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
  }

  // 7
  @Test
  void 로그인_없이_리뷰를_쓰면_401이다() throws Exception {
    // 02.2부터 리뷰 목록 GET은 비로그인도 열려서, 이 경로에서 막히는 것은 쓰기 POST다
    기관("1230000", "가기관");

    mockMvc
        .perform(
            post("/api/agencies/1230000/reviews")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
  }
}
