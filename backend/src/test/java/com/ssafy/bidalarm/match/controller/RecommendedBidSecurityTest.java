package com.ssafy.bidalarm.match.controller;

import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.bid.service.BidDetailService;
import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import com.ssafy.bidalarm.match.dto.RecommendedBidResponse;
import com.ssafy.bidalarm.match.service.RecommendedBidService;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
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

/** FR-MATCH-01.5 GET /api/bids/recommended 로그인 필수·공개 경로 유지 (보안). */
@SpringBootTest
@AutoConfigureMockMvc
@Import(RecommendedBidSecurityTest.FixedClockConfig.class)
class RecommendedBidSecurityTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String PATH = "/api/bids/recommended";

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

  @MockitoBean RecommendedBidService recommendedBidService;
  @MockitoBean BidDetailService bidDetailService;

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

  private void 응답은_401_UNAUTHORIZED(ResultActions r) throws Exception {
    r.andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
  }

  // 케이스 1
  @Test
  void 헤더가_없으면_맞춤목록은_401이고_서비스를_안_부른다() throws Exception {
    응답은_401_UNAUTHORIZED(mockMvc.perform(get(PATH)));

    verifyNoInteractions(recommendedBidService);
  }

  @Test
  void 깨진_토큰이면_맞춤목록은_401이고_서비스를_안_부른다() throws Exception {
    응답은_401_UNAUTHORIZED(mockMvc.perform(get(PATH).header("Authorization", "Bearer abc")));

    verifyNoInteractions(recommendedBidService);
  }

  @Test
  void 만료_토큰이면_맞춤목록은_401이고_서비스를_안_부른다() throws Exception {
    응답은_401_UNAUTHORIZED(mockMvc.perform(get(PATH).header("Authorization", "Bearer " + 만료토큰())));

    verifyNoInteractions(recommendedBidService);
  }

  // 케이스 8
  @Test
  void 유효_토큰이면_맞춤_서비스만_불리고_상세_서비스는_안_불린다() throws Exception {
    given(recommendedBidService.recommend(any(), any(), anyInt(), anyInt()))
        .willReturn(
            new RecommendedBidResponse(
                List.of(), 1, 20, 0, 0, LocalDateTime.of(2026, 12, 1, 8, 0)));

    mockMvc.perform(get(PATH).header("Authorization", "Bearer " + 유효토큰()));

    verify(recommendedBidService).recommend(any(), any(), anyInt(), anyInt());
    verifyNoInteractions(bidDetailService);
  }

  // 케이스 9 (회귀 보호: 지금도 공개)
  @Test
  void 헤더_없는_공고목록은_401이_아니다() throws Exception {
    mockMvc.perform(get("/api/bids")).andExpect(status().is(not(401)));
  }

  @Test
  void 헤더_없는_카테고리는_401이_아니다() throws Exception {
    mockMvc.perform(get("/api/bids/categories")).andExpect(status().is(not(401)));
  }

  @Test
  void 헤더_없는_공고상세는_401이_아니다() throws Exception {
    mockMvc.perform(get("/api/bids/R26BK00000001")).andExpect(status().is(not(401)));
  }

  // 케이스 10
  @Test
  void 헤더_없이_page가_틀려도_400이_아니라_401이다() throws Exception {
    응답은_401_UNAUTHORIZED(mockMvc.perform(get(PATH).param("page", "abc")));
  }

  // FR-MATCH-01.9 케이스 9 (회귀 보호)
  @Test
  void 헤더_없이_sort가_틀려도_400이_아니라_401이고_서비스를_안_부른다() throws Exception {
    응답은_401_UNAUTHORIZED(mockMvc.perform(get(PATH).param("sort", "abc")));

    verifyNoInteractions(recommendedBidService);
  }
}
