package com.ssafy.bidalarm.plan.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.plan.domain.PlanWatchRow;
import com.ssafy.bidalarm.plan.dto.PlanGiveUpResponse;
import com.ssafy.bidalarm.plan.mapper.PlanGiveUpMapper;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/** FR-PLAN-01.5 포기 시각은 초 아래를 버린 KST 벽시계로 쓴다 (MySQL DATETIME 반올림 방지). */
class PlanGiveUpServiceTest {

  @Test
  @DisplayName("[초 아래 버림] 시계에 나노초가 있어도 매퍼에 넘기는 시각과 응답은 2026-12-03T10:00:00이다")
  void 포기_시각은_초_아래를_버린다() {
    // Given 0.7초가 붙은 고정 시계 (UTC 01:00:00.700 = KST 10:00:00.700)
    Clock clock = Clock.fixed(Instant.parse("2026-12-03T01:00:00.700Z"), ZoneOffset.UTC);
    PlanGiveUpMapper mapper = mock(PlanGiveUpMapper.class);
    LocalDateTime expected = LocalDateTime.of(2026, 12, 3, 10, 0, 0);
    when(mapper.giveUp(anyLong(), anyLong(), anyLong(), any())).thenReturn(1);
    when(mapper.findWatch(anyLong(), anyLong())).thenReturn(new PlanWatchRow("PREP", expected));
    PlanGiveUpService service = new PlanGiveUpService(mapper, clock);

    // When
    PlanGiveUpResponse response = service.giveUp(new AuthMember(9102L, 9001L, "MEMBER"), 7L);

    // Then
    ArgumentCaptor<LocalDateTime> written = ArgumentCaptor.forClass(LocalDateTime.class);
    verify(mapper).giveUp(anyLong(), anyLong(), anyLong(), written.capture());
    assertThat(written.getValue()).isEqualTo(expected);
    assertThat(response.gaveUpAt()).isEqualTo(expected);
  }
}
