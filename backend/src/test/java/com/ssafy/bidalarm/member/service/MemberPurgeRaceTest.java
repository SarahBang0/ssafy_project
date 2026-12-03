package com.ssafy.bidalarm.member.service;

import static com.ssafy.bidalarm.member.service.MemberPurgeFixtures.JAN_2_START;
import static com.ssafy.bidalarm.member.service.MemberPurgeFixtures.KST;
import static com.ssafy.bidalarm.member.service.MemberPurgeFixtures.clean;
import static com.ssafy.bidalarm.member.service.MemberPurgeFixtures.freezeUpdatedAt;
import static com.ssafy.bidalarm.member.service.MemberPurgeFixtures.insertCompany;
import static com.ssafy.bidalarm.member.service.MemberPurgeFixtures.insertMember;
import static com.ssafy.bidalarm.member.service.MemberPurgeFixtures.insertTokens;
import static com.ssafy.bidalarm.member.service.MemberPurgeFixtures.row;
import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.member.mapper.MemberMapper;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-USER-09.3 찾은 대상을 다른 실행이 먼저 지운 경우 (케이스 4). 고정 시계 2027-01-02 00:00 KST. */
@SpringBootTest
class MemberPurgeRaceTest {

  /** findPurgeableIds가 대신 돌려줄 낡은 목록. null이면 진짜 결과. */
  private static final AtomicReference<List<Long>> STALE = new AtomicReference<>();

  /** 매퍼 호출 기록 ("purge:1"처럼). */
  private static final List<String> CALLS = new CopyOnWriteArrayList<>();

  @TestConfiguration
  static class StaleFindConfig {
    @Bean
    @Primary
    Clock fixedClock() {
      return Clock.fixed(JAN_2_START, KST);
    }

    @Bean
    @Primary
    MemberMapper staleMemberMapper(@Qualifier("memberMapper") MemberMapper real) {
      return (MemberMapper)
          Proxy.newProxyInstance(
              MemberMapper.class.getClassLoader(),
              new Class<?>[] {MemberMapper.class},
              (proxy, method, args) -> {
                if (method.getName().equals("purge")) {
                  CALLS.add("purge:" + args[0]);
                }
                if (method.getName().equals("findPurgeableIds") && STALE.get() != null) {
                  return STALE.get();
                }
                try {
                  return method.invoke(real, args);
                } catch (InvocationTargetException e) {
                  throw e.getCause();
                }
              });
    }
  }

  @Autowired JdbcTemplate jdbc;
  @Autowired MemberPurgeService service;

  @BeforeEach
  void setUp() {
    clean(jdbc);
    CALLS.clear();
    STALE.set(null);
    insertCompany(jdbc, 10);
    insertMember(jdbc, 1, 10, "kim@a.com", "김철수", "INACTIVE", LocalDate.of(2026, 12, 3));
    insertTokens(jdbc, 1);
  }

  @AfterEach
  void tearDown() {
    STALE.set(null);
    clean(jdbc);
  }

  // 4
  @Test
  void 찾은_대상을_다른_실행이_먼저_지웠으면_0이고_값과_updated_at이_그대로다() {
    // Given 한 번 실제로 지운 뒤 updated_at을 고정, 대상 찾기는 이미 지운 id를 돌려줌
    assertThat(service.purge()).isEqualTo(1);
    freezeUpdatedAt(jdbc, 1);
    Map<String, Object> before = row(jdbc, 1);
    CALLS.clear();
    STALE.set(List.of(1L));

    // When
    int purged = service.purge();

    // Then 낡은 id로 UPDATE까지 갔는데 조건이 막았다
    assertThat(CALLS).contains("purge:1");
    assertThat(purged).isZero();
    assertThat(row(jdbc, 1)).isEqualTo(before);
  }
}
