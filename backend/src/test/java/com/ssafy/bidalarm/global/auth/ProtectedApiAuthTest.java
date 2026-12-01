package com.ssafy.bidalarm.global.auth;

import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
@Import(ProtectedApiAuthTest.FixedClockConfig.class)
class ProtectedApiAuthTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String OTHER_KEY = "another-test-only-secret-key-0123456789-abcdef";

  /** 검사 시각 2026-12-01 10:00 KST. */
  @TestConfiguration
  static class FixedClockConfig {
    @Bean
    @Primary
    Clock fixedClock() {
      return Clock.fixed(Instant.parse("2026-12-01T01:00:00Z"), KST);
    }
  }

  @Autowired MockMvc mockMvc;
  @Autowired AccessTokenProvider accessTokenProvider;

  @Value("${auth.jwt.secret}")
  String secret;

  private String 유효토큰() {
    return accessTokenProvider.issue(999L, 10L, "OWNER").token();
  }

  /** 09:30 발급 + 30분 = 10:00 정각 만료. 검사 시각 10:00. */
  private String 만료토큰() {
    Clock at0930 = Clock.fixed(Instant.parse("2026-12-01T00:30:00Z"), KST);
    return new AccessTokenProvider(secret, at0930).issue(999L, 10L, "OWNER").token();
  }

  private String 다른키토큰() {
    Clock at1000 = Clock.fixed(Instant.parse("2026-12-01T01:00:00Z"), KST);
    return new AccessTokenProvider(OTHER_KEY, at1000).issue(999L, 10L, "OWNER").token();
  }

  private ResultActions 요청(String path, String authorization) throws Exception {
    return mockMvc.perform(get(path).header("Authorization", authorization));
  }

  private void 응답은_401_UNAUTHORIZED(ResultActions r) throws Exception {
    r.andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
  }

  // 케이스 1
  @Test
  void 유효한_Bearer_토큰이면_보호API가_200이고_컨트롤러가_회원을_받는다() throws Exception {
    요청("/api/test-auth/me", "Bearer " + 유효토큰())
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.memberId").value(999))
        .andExpect(jsonPath("$.data.companyId").value(10))
        .andExpect(jsonPath("$.data.role").value("OWNER"));
  }

  // 케이스 2
  @Test
  void 헤더가_없으면_보호API는_401_UNAUTHORIZED이다() throws Exception {
    응답은_401_UNAUTHORIZED(mockMvc.perform(get("/api/test-auth/me")));
  }

  // 케이스 3
  @Test
  void 빈_헤더값이면_보호API는_401이다() throws Exception {
    응답은_401_UNAUTHORIZED(요청("/api/test-auth/me", ""));
  }

  @Test
  void Basic_방식이면_보호API는_401이다() throws Exception {
    응답은_401_UNAUTHORIZED(요청("/api/test-auth/me", "Basic abc"));
  }

  @Test
  void 소문자_bearer이면_유효토큰이어도_보호API는_401이다() throws Exception {
    응답은_401_UNAUTHORIZED(요청("/api/test-auth/me", "bearer " + 유효토큰()));
  }

  @Test
  void Bearer_뒤가_비어_있으면_보호API는_401이다() throws Exception {
    응답은_401_UNAUTHORIZED(요청("/api/test-auth/me", "Bearer "));
  }

  // 케이스 4
  @Test
  void 깨진_토큰이면_보호API는_401이다() throws Exception {
    응답은_401_UNAUTHORIZED(요청("/api/test-auth/me", "Bearer abc"));
  }

  @Test
  void 만료_시각_정각의_토큰이면_보호API는_401이다() throws Exception {
    응답은_401_UNAUTHORIZED(요청("/api/test-auth/me", "Bearer " + 만료토큰()));
  }

  @Test
  void 다른_키로_서명한_토큰이면_보호API는_401이다() throws Exception {
    응답은_401_UNAUTHORIZED(요청("/api/test-auth/me", "Bearer " + 다른키토큰()));
  }

  // 케이스 5
  @Test
  void 헤더가_없으면_공개API는_200이고_회원은_null이다() throws Exception {
    mockMvc
        .perform(get("/test-auth/optional"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data").value(nullValue()));
  }

  // 케이스 6
  @Test
  void 유효한_토큰이면_공개API도_회원을_받는다() throws Exception {
    요청("/test-auth/optional", "Bearer " + 유효토큰())
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.memberId").value(999))
        .andExpect(jsonPath("$.data.companyId").value(10))
        .andExpect(jsonPath("$.data.role").value("OWNER"));
  }

  // 케이스 7
  @Test
  void 만료_토큰이면_공개API도_401이다() throws Exception {
    응답은_401_UNAUTHORIZED(요청("/test-auth/optional", "Bearer " + 만료토큰()));
  }

  @Test
  void Basic_방식이면_공개API도_401이다() throws Exception {
    응답은_401_UNAUTHORIZED(요청("/test-auth/optional", "Basic abc"));
  }

  // 케이스 8
  @Test
  void auth_경로는_만료_토큰이어도_헤더를_안_보고_200이며_회원은_null이다() throws Exception {
    요청("/api/auth/test-echo", "Bearer " + 만료토큰())
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data").value(nullValue()));
  }

  @Test
  void auth_경로는_Basic_헤더여도_200이며_회원은_null이다() throws Exception {
    요청("/api/auth/test-echo", "Basic abc")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data").value(nullValue()));
  }

  // 케이스 9
  @Test
  void 헤더_없는_home은_401이_아니다() throws Exception {
    mockMvc.perform(get("/api/home")).andExpect(status().is(not(401)));
  }

  @Test
  void 헤더_없는_공고목록은_401이_아니다() throws Exception {
    mockMvc.perform(get("/api/bids")).andExpect(status().is(not(401)));
  }

  @Test
  void 헤더_없는_api_docs는_401이_아니다() throws Exception {
    mockMvc.perform(get("/v3/api-docs")).andExpect(status().is(not(401)));
  }

  @Test
  void 목록에_없는_api_경로는_헤더가_없으면_401이다() throws Exception {
    응답은_401_UNAUTHORIZED(mockMvc.perform(get("/api/anything")));
  }

  // 케이스 10
  @Test
  void api_docs에_bearerAuth_보안_스킴이_있다() throws Exception {
    mockMvc
        .perform(get("/v3/api-docs"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.type").value("http"))
        .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
        .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.bearerFormat").value("JWT"));
  }

  // 케이스 10 보강 (#198 리뷰): 스킴만 있으면 Swagger UI가 요청에 토큰을 붙이지 않는다
  @Test
  void api_docs의_최상위_security에_bearerAuth가_적용돼_있다() throws Exception {
    mockMvc
        .perform(get("/v3/api-docs"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.security[0].bearerAuth").isArray());
  }

  // 케이스 9 보강 (#198 리뷰): 공개 규칙 GET /api/bids/* 를 실제 상세 경로로 확인
  @Test
  void 헤더_없는_공고상세는_401이_아니다() throws Exception {
    mockMvc.perform(get("/api/bids/R26BK01736987")).andExpect(status().is(not(401)));
  }
}
