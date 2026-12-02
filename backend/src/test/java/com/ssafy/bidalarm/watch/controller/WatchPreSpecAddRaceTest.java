package com.ssafy.bidalarm.watch.controller;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

/**
 * FR-WATCH-01.2 [8] 같은 회사·같은 사전규격 동시 POST. 실제 트랜잭션 두 개가 필요하므로 {@code @Transactional} 롤백 없이 매 라운드 직접
 * 지운다. H2의 UK(uk_watch_pre_spec)로 확인한다.
 */
class WatchPreSpecAddRaceTest extends WatchApiTestBase {

  private static final int ROUNDS = 30;

  /** 응답 상태와 본문의 watchId. */
  private record Outcome(int status, long watchId) {}

  private Callable<Outcome> request(String authorization, CyclicBarrier gate) {
    return () -> {
      gate.await(10, TimeUnit.SECONDS);
      MvcResult result = postPreSpecWatch(authorization, PRE_SPEC).andReturn();
      long watchId =
          objectMapper
              .readTree(result.getResponse().getContentAsString())
              .path("data")
              .path("watchId")
              .asLong(-1);
      return new Outcome(result.getResponse().getStatus(), watchId);
    };
  }

  // 8
  @Test
  @DisplayName("[8] 같은 회사가 같은 사전규격을 두 스레드로 동시에 찜하면 201과 200이 하나씩이고 watchId가 같으며 행은 하나다")
  void 동시에_찜해도_201과_200_하나씩이고_행은_하나다() throws Exception {
    ExecutorService pool = Executors.newFixedThreadPool(2);
    try {
      String authorization = 김철수();
      for (int round = 1; round <= ROUNDS; round++) {
        // Given 찜이 없는 상태에서 시작 (라운드마다 비운다)
        jdbc.update("DELETE FROM watch WHERE company_id = ?", COMPANY_A);
        CyclicBarrier gate = new CyclicBarrier(2);

        // When 두 스레드가 동시에 POST
        Future<Outcome> first = pool.submit(request(authorization, gate));
        Future<Outcome> second = pool.submit(request(authorization, gate));
        List<Outcome> outcomes = new ArrayList<>(List.of(first.get(), second.get()));

        // Then
        String message = "라운드 " + round + ": " + outcomes;
        assertThat(outcomes)
            .as(message)
            .extracting(Outcome::status)
            .containsExactlyInAnyOrder(200, 201);
        assertThat(outcomes.get(0).watchId())
            .as(message)
            .isPositive()
            .isEqualTo(outcomes.get(1).watchId());
        assertThat(watchRows(COMPANY_A)).as(message).hasSize(1);
        assertThat(asLong(watchRows(COMPANY_A).get(0).get("ID")))
            .as(message)
            .isEqualTo(outcomes.get(0).watchId());
      }
    } finally {
      pool.shutdownNow();
    }
  }
}
