package com.ssafy.bidalarm.agency.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.agency.mapper.AgencyReviewMapper;
import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import java.time.Clock;
import java.time.Instant;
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
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * FR-REVIEW-02.1 6번 동시 쓰기. 리뷰 매퍼를 목으로 바꿔 「확인할 때는 없었는데 저장할 때 유일 키에 걸린」 순간을 흉내 낸다. 쓰기에는 트랜잭션이 없고, 걸리면
 * 기존 번호를 다시 읽는다(정한 것 6번).
 */
@SpringBootTest
@AutoConfigureMockMvc
class AgencyReviewCreateRaceTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String BODY =
      "{\"ratingChange\":4,\"ratingPayment\":5,\"ratingCommunication\":3,\"content\":\"좋아요\"}";

  @TestConfiguration
  static class TestBeans {
    @Bean
    @Primary
    Clock fixedClock() {
      return Clock.fixed(Instant.parse("2026-12-05T01:00:00.123Z"), KST);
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
            + " VALUES (1, 10, 'owner@member.test', 'x', '홍길동', 'OWNER', 'ACTIVE')");
    jdbc.update("INSERT INTO agency (code, name) VALUES ('A1', '가기관')");
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM agency_review");
    jdbc.update("DELETE FROM agency");
    jdbc.update("DELETE FROM refresh_token");
    jdbc.update("DELETE FROM member");
    jdbc.update("DELETE FROM company");
  }

  private ResultActions write() throws Exception {
    return mockMvc.perform(
        post("/api/agencies/A1/reviews")
            .contentType(MediaType.APPLICATION_JSON)
            .content(BODY)
            .header(
                "Authorization", "Bearer " + accessTokenProvider.issue(1, 10, "OWNER").token()));
  }

  // 6
  @Test
  void 확인은_통과했는데_저장이_유일_키에_걸리면_다시_읽은_먼저_생긴_번호로_409이다() throws Exception {
    // Given 처음 확인은 없음, 저장은 유일 키 예외, 다시 읽으면 먼저 생긴 리뷰 77
    when(agencyReviewMapper.findReviewId(anyLong(), anyLong()))
        .thenReturn(Optional.empty(), Optional.of(77L));
    doThrow(new DuplicateKeyException("uk_agency_review_member_agency"))
        .when(agencyReviewMapper)
        .insert(any());

    // When / Then
    write()
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error.code").value("REVIEW_ALREADY_EXISTS"))
        .andExpect(jsonPath("$.error.details.reviewId").value(77));
  }

  // 6
  @Test
  void 저장이_유일_키가_아닌_다른_DB_예외로_실패하면_삼키지_않고_500이다() throws Exception {
    // Given 확인은 없음, 저장은 DB 연결 오류
    when(agencyReviewMapper.findReviewId(anyLong(), anyLong())).thenReturn(Optional.empty());
    doThrow(new DataAccessResourceFailureException("db down"))
        .when(agencyReviewMapper)
        .insert(any());

    // When / Then
    write()
        .andExpect(status().isInternalServerError())
        .andExpect(jsonPath("$.error.code").value("INTERNAL_ERROR"));
    verify(agencyReviewMapper).insert(any());
  }
}
