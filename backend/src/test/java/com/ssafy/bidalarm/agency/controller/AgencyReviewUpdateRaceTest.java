package com.ssafy.bidalarm.agency.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.agency.mapper.AgencyReviewMapper;
import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** FR-REVIEW-02.3 6번 확인한 뒤 저장 전에 지워진 경우. 리뷰 매퍼를 목으로 바꿔 「쓴 회원 확인은 통과했는데 저장에서 바뀐 행이 0」인 순간을 흉내 낸다. */
@SpringBootTest
@AutoConfigureMockMvc
class AgencyReviewUpdateRaceTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String BODY =
      "{\"ratingChange\":4,\"ratingPayment\":5,\"ratingCommunication\":3,\"content\":\"좋아요\"}";

  @TestConfiguration
  static class TestBeans {
    @Bean
    @Primary
    Clock fixedClock() {
      return Clock.fixed(Instant.parse("2026-12-05T01:00:05.700Z"), KST);
    }
  }

  @Autowired MockMvc mockMvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired AccessTokenProvider accessTokenProvider;
  @MockitoBean AgencyReviewMapper agencyReviewMapper;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (2, 10, 'member@member.test', 'x', '박둘째', 'MEMBER', 'ACTIVE')");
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
  void 확인은_통과했는데_저장에서_바뀐_행이_0이면_404_REVIEW_NOT_FOUND이고_500이_아니다() throws Exception {
    // Given 리뷰 100은 쓴 회원(2)의 것으로 보이지만 저장할 때는 이미 지워졌다
    when(agencyReviewMapper.findOwnerId(anyLong())).thenReturn(Optional.of(2L));
    when(agencyReviewMapper.update(
            anyLong(),
            anyLong(),
            anyInt(),
            anyInt(),
            anyInt(),
            anyString(),
            any(LocalDateTime.class)))
        .thenReturn(0);

    // When / Then
    mockMvc
        .perform(
            put("/api/reviews/100")
                .contentType(MediaType.APPLICATION_JSON)
                .content(BODY)
                .header(
                    "Authorization",
                    "Bearer " + accessTokenProvider.issue(2, 10, "MEMBER").token()))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error.code").value("REVIEW_NOT_FOUND"))
        .andExpect(jsonPath("$.error.message").value("리뷰를 찾을 수 없어요"));
  }
}
