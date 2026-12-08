package com.ssafy.bidalarm.member.controller;

import static com.ssafy.bidalarm.member.controller.GoogleSignupFixtures.EMAIL;
import static com.ssafy.bidalarm.member.controller.GoogleSignupFixtures.KST;
import static com.ssafy.bidalarm.member.controller.GoogleSignupFixtures.SUB;
import static com.ssafy.bidalarm.member.controller.GoogleSignupFixtures.T1200;
import static com.ssafy.bidalarm.member.controller.GoogleSignupFixtures.counts;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.auth.GoogleTicketProvider;
import com.ssafy.bidalarm.global.auth.GoogleTicketProvider.Purpose;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

/** FR-USER-10.4 같은 확인표·비밀번호로 동시에 두 번 잇기 (케이스 10). */
@SpringBootTest
@AutoConfigureMockMvc
class GoogleLinkRaceTest {

  private static final String PASSWORD = "Passw0rd!";

  @TestConfiguration
  static class FixedClockConfig {
    @Bean
    @Primary
    Clock fixedClock() {
      return Clock.fixed(T1200, KST);
    }
  }

  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired JdbcTemplate jdbc;
  @Autowired GoogleTicketProvider ticketProvider;
  @Autowired PasswordEncoder encoder;

  @BeforeEach
  void setUp() {
    GoogleSignupFixtures.clean(jdbc);
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (1, 10, ?, ?, '홍길동', 'OWNER', 'ACTIVE')",
        EMAIL,
        encoder.encode(PASSWORD));
  }

  @AfterEach
  void tearDown() {
    GoogleSignupFixtures.clean(jdbc);
  }

  // 10
  @Test
  void 같은_확인표로_동시에_두_번_이으면_하나는_200_하나는_409이고_member_oauth는_한_행이다() throws Exception {
    // Given
    String body =
        objectMapper.writeValueAsString(
            Map.of("ticket", ticketProvider.issue(Purpose.LINK, SUB, EMAIL), "password", PASSWORD));
    CountDownLatch ready = new CountDownLatch(2);
    CountDownLatch go = new CountDownLatch(1);
    Callable<Integer> request =
        () -> {
          ready.countDown();
          go.await();
          return mockMvc
              .perform(
                  post("/api/auth/google/link")
                      .contentType(MediaType.APPLICATION_JSON)
                      .content(body))
              .andReturn()
              .getResponse()
              .getStatus();
        };
    ExecutorService pool = Executors.newFixedThreadPool(2);

    // When
    List<Integer> statuses = new ArrayList<>();
    try {
      Future<Integer> first = pool.submit(request);
      Future<Integer> second = pool.submit(request);
      ready.await();
      go.countDown();
      statuses.add(first.get());
      statuses.add(second.get());
    } finally {
      pool.shutdownNow();
    }

    // Then
    assertThat(statuses).containsExactlyInAnyOrder(200, 409);
    assertThat(counts(jdbc)).containsEntry("member_oauth", 1);
  }
}
