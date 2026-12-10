package com.ssafy.bidalarm.agency.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.bidalarm.agency.dto.AgencyDetail;
import com.ssafy.bidalarm.agency.mapper.AgencyMapper;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** FR-REVIEW-01.10 서비스가 매퍼에 넘기는 기준 시각(주입 시계 - 1년). */
@SpringBootTest
@Import(AgencyServiceRecentYearTest.MutableClockConfig.class)
class AgencyServiceRecentYearTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");

  static class MutableClock extends Clock {
    volatile Instant now = Instant.parse("2026-12-09T01:00:00Z");

    @Override
    public ZoneId getZone() {
      return KST;
    }

    @Override
    public Clock withZone(ZoneId zone) {
      return Clock.fixed(now, zone);
    }

    @Override
    public Instant instant() {
      return now;
    }
  }

  @TestConfiguration
  static class MutableClockConfig {
    @Bean
    @Primary
    MutableClock testClock() {
      return new MutableClock();
    }
  }

  @Autowired AgencyService service;
  @Autowired MutableClock clock;
  @MockitoBean AgencyMapper mapper;

  @BeforeEach
  void setUp() {
    when(mapper.findByCode(anyString())).thenReturn(Optional.of(new AgencyDetail("ABC", "가기관")));
    when(mapper.findOpenBids(anyString(), any(), anyInt())).thenReturn(List.of());
    when(mapper.findRecentBids(anyString(), anyInt())).thenReturn(List.of());
  }

  // 7
  @Test
  void 기준_시각은_시계의_KST_지금에서_1년_뺀_값이고_건수가_그대로_담긴다() {
    clock.now = Instant.parse("2026-12-09T01:00:00Z");
    when(mapper.countRecentYearBids("ABC", LocalDateTime.of(2025, 12, 9, 10, 0))).thenReturn(3L);

    AgencyDetail detail = service.getDetail("ABC");

    verify(mapper).countRecentYearBids("ABC", LocalDateTime.of(2025, 12, 9, 10, 0));
    assertThat(detail.recentYearBidCount()).isEqualTo(3);
  }

  // 8
  @Test
  void 윤일이면_기준_시각은_다음_해_2월_28일이다() {
    clock.now = Instant.parse("2028-02-29T01:00:00Z");

    service.getDetail("ABC");

    verify(mapper).countRecentYearBids("ABC", LocalDateTime.of(2027, 2, 28, 10, 0));
  }
}
