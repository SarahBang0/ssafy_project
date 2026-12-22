package com.ssafy.bidalarm.prespec.controller;

import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import com.ssafy.bidalarm.prespec.dto.PreSpecDetail;
import com.ssafy.bidalarm.prespec.service.PreSpecDetailService;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** FR-PRESPEC-01.5 GET /api/pre-specs/{preSpecNo} 로그인 없이 열림 (보안). */
@SpringBootTest
@AutoConfigureMockMvc
@Import(PreSpecDetailSecurityTest.FixedClockConfig.class)
class PreSpecDetailSecurityTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String NO = "R26BD00271675";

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
  @Autowired AccessTokenProvider accessTokenProvider;

  @MockitoBean PreSpecDetailService preSpecDetailService;

  @Value("${auth.jwt.secret}")
  String secret;

  /** 09:30 발급 + 30분 = 10:00 정각 만료. 검사 시각 10:00. */
  private String 만료토큰() {
    Clock at0930 = Clock.fixed(Instant.parse("2026-12-05T00:30:00Z"), KST);
    return new AccessTokenProvider(secret, at0930).issue(999L, 10L, "OWNER").token();
  }

  private void 응답은_401_UNAUTHORIZED(ResultActions r) throws Exception {
    r.andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
  }

  // 케이스 1
  @Test
  void 헤더_없이_사전규격_상세를_부르면_200이다() throws Exception {
    given(preSpecDetailService.getDetail(NO))
        .willReturn(
            new PreSpecDetail(
                NO, "제목", null, null, null, null, null, null, List.of(), List.of(), null, null, null,
                false, null));

    mockMvc.perform(get("/api/pre-specs/" + NO)).andExpect(status().isOk());
  }

  // 케이스 2
  @Test
  void 헤더_없이_POST와_목록과_하위_경로는_401이다() throws Exception {
    응답은_401_UNAUTHORIZED(mockMvc.perform(post("/api/pre-specs/x")));
    응답은_401_UNAUTHORIZED(mockMvc.perform(post("/api/pre-specs")));
    응답은_401_UNAUTHORIZED(mockMvc.perform(get("/api/pre-specs/x/y")));
  }

  // 케이스 3
  @Test
  void 만료_토큰과_깨진_토큰은_401_UNAUTHORIZED이다() throws Exception {
    응답은_401_UNAUTHORIZED(
        mockMvc.perform(get("/api/pre-specs/" + NO).header("Authorization", "Bearer " + 만료토큰())));
    응답은_401_UNAUTHORIZED(
        mockMvc.perform(get("/api/pre-specs/" + NO).header("Authorization", "Bearer abc")));
  }
}
