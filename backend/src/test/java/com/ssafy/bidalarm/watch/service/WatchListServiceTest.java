package com.ssafy.bidalarm.watch.service;

import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.bidalarm.bid.mapper.CollectLogMapper;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.watch.mapper.WatchListMapper;
import java.time.Clock;
import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * FR-WATCH-03.4 [11] (#308 리뷰 참고) 요청당 now는 한 번만 읽는다. 매퍼·시계를 목으로 둔 서비스 단위 테스트로, 목록 한 번 조립에 {@code
 * Clock.instant()}가 한 번만 불리는지 본다 (API 쪽 [11]은 {@code WatchListPreSpecTest}).
 */
@ExtendWith(MockitoExtension.class)
class WatchListServiceTest {

  private static final AuthMember MEMBER = new AuthMember(9101L, 9001L, "OWNER");
  private static final Instant NOW = Instant.parse("2026-12-03T01:00:00Z");

  @Mock WatchListMapper mapper;
  @Mock CollectLogMapper collectLogMapper;
  @Mock Clock clock;

  // 11
  @Test
  @DisplayName("[11] 목록을 한 번 만들 때 Clock.instant()는 정확히 1번 읽는다")
  void 목록_한_번에_clock_instant를_한_번만_읽는다() {
    // Given 매퍼는 빈 결과 (기본 응답), 시계는 고정 시각
    when(clock.instant()).thenReturn(NOW);
    WatchListService service = new WatchListService(mapper, collectLogMapper, clock);

    // When
    service.list(MEMBER, 1, 20);

    // Then
    verify(clock, times(1)).instant();
  }
}
