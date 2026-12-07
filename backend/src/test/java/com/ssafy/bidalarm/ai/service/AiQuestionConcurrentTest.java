package com.ssafy.bidalarm.ai.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.ai.dto.AiQuestionRequest;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * FR-AI-01.7 10번 동시 접수. 테스트 트랜잭션 없이 실제로 커밋되는 통합 테스트다(정한 것 19·49번). 회원 행 잠금이 없으면 둘 다 202가 되어 행이 2개가
 * 생긴다.
 */
@SpringBootTest
class AiQuestionConcurrentTest {

  private static final AuthMember MEMBER = new AuthMember(1, 10, "OWNER");

  @Autowired AiQuestionService service;
  @Autowired JdbcTemplate jdbc;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (1, 10, 'owner@member.test', 'x', '홍길동', 'OWNER', 'ACTIVE')");
    jdbc.update("INSERT INTO bid (bid_no) VALUES ('R26BK001')");
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM ai_question");
    jdbc.update("DELETE FROM bid");
    jdbc.update("DELETE FROM refresh_token");
    jdbc.update("DELETE FROM member");
    jdbc.update("DELETE FROM company");
  }

  // 10
  @Test
  void 같은_회원이_동시에_두_번_접수하면_한_번은_202이고_한_번은_429이며_행은_하나다() throws Exception {
    // Given 같은 회원이 같은 시각에 출발하는 스레드 2개
    CyclicBarrier start = new CyclicBarrier(2);
    Callable<String> attempt =
        () -> {
          start.await(5, TimeUnit.SECONDS);
          try {
            service.create(MEMBER, new AiQuestionRequest("BID", "R26BK001", "질문"));
            return "OK";
          } catch (BusinessException e) {
            return e.getErrorCode().name();
          }
        };
    ExecutorService pool = Executors.newFixedThreadPool(2);

    // When 둘 다 끝까지 기다린다
    List<String> results = new ArrayList<>();
    try {
      Future<String> first = pool.submit(attempt);
      Future<String> second = pool.submit(attempt);
      results.add(first.get(30, TimeUnit.SECONDS));
      results.add(second.get(30, TimeUnit.SECONDS));
    } finally {
      pool.shutdownNow();
    }

    // Then
    assertThat(results).containsExactlyInAnyOrder("OK", ErrorCode.AI_QUESTION_IN_PROGRESS.name());
    assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM ai_question", Integer.class)).isEqualTo(1);
  }
}
