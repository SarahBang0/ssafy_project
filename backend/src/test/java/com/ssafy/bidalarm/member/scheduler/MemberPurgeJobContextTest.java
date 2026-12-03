package com.ssafy.bidalarm.member.scheduler;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.bid.scheduler.BidCollectScheduler;
import com.ssafy.bidalarm.bid.scheduler.InitialLoadRunner;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.ScheduledAnnotationBeanPostProcessor;
import org.springframework.scheduling.config.CronTask;
import org.springframework.scheduling.config.ScheduledTask;
import org.springframework.scheduling.support.ScheduledMethodRunnable;

/**
 * FR-USER-09.5 케이스 2(켤 때 실행·순서)·4(0시 예약, 수집은 예약 안 됨). 실제 앱을 설정 true로 켠다. 이 테스트만의 H2를 쓰고, 날짜는 오래전
 * (2026-01-01)이라 실제 시계와 무관하다.
 */
@SpringBootTest(
    properties = {
      "member.purge.enabled=true",
      "spring.datasource.url=jdbc:h2:mem:memberpurgejob;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1"
    })
@Import(MemberPurgeJobContextTest.SeedBeforeStart.class)
class MemberPurgeJobContextTest {

  /** 켜기 전에 있던 데이터. MemberPurgeJob(@Order 0)보다 먼저 도는 러너로 넣는다. */
  @TestConfiguration
  static class SeedBeforeStart {
    @Bean
    SeedRunner seedRunner(JdbcTemplate jdbc) {
      return new SeedRunner(jdbc);
    }
  }

  @Order(-1)
  static class SeedRunner implements ApplicationRunner {
    private final JdbcTemplate jdbc;

    SeedRunner(JdbcTemplate jdbc) {
      this.jdbc = jdbc;
    }

    @Override
    public void run(ApplicationArguments args) {
      jdbc.update("INSERT INTO company (id, name) VALUES (9501, '가나다건설')");
      jdbc.update(
          "INSERT INTO member (id, company_id, email, password_hash, name, role, status,"
              + " withdrawn_on) VALUES (9501, 9501, 'kim@a.com', 'hash-9501', '김철수', 'OWNER',"
              + " 'INACTIVE', DATE '2026-01-01')");
    }
  }

  @Autowired JdbcTemplate jdbc;
  @Autowired ApplicationContext context;

  private List<ScheduledTask> scheduledTasks() {
    return List.copyOf(
        context.getBean(ScheduledAnnotationBeanPostProcessor.class).getScheduledTasks());
  }

  private static Stream<ScheduledMethodRunnable> methodRunnables(List<ScheduledTask> tasks) {
    return tasks.stream()
        .map(ScheduledTask::getTask)
        .map(task -> task.getRunnable())
        .filter(ScheduledMethodRunnable.class::isInstance)
        .map(ScheduledMethodRunnable.class::cast);
  }

  // 2
  @Test
  void 켜기_전에_있던_30일_지난_회원이_앱을_켜면_지워진다() {
    // Given: 2026-01-01에 탈퇴한 회원이 켜기 전에 있었음 (SeedRunner)
    // When: 앱이 이미 켜졌음
    // Then
    String email = jdbc.queryForObject("SELECT email FROM member WHERE id = 9501", String.class);
    assertThat(email).isEqualTo("withdrawn-9501");
  }

  // 2
  @Test
  void 켤_때_실행은_Order_0이고_공고_초기_적재보다_먼저다() {
    // Given / When
    Order job = MemberPurgeJob.class.getAnnotation(Order.class);
    Order initialLoad = InitialLoadRunner.class.getAnnotation(Order.class);

    // Then
    assertThat(job).isNotNull();
    assertThat(job.value()).isZero();
    assertThat(job.value()).isLessThan(initialLoad.value());
  }

  // 4
  @Test
  void 수집_설정이_없어도_매일_0시_지우기가_예약된다() {
    // Given: member.purge.enabled=true, 수집 설정 없음
    // When
    List<ScheduledTask> tasks = scheduledTasks();

    // Then
    long daily =
        tasks.stream()
            .map(ScheduledTask::getTask)
            .filter(CronTask.class::isInstance)
            .map(CronTask.class::cast)
            .filter(task -> task.getRunnable() instanceof ScheduledMethodRunnable)
            .filter(
                task ->
                    ((ScheduledMethodRunnable) task.getRunnable()).getTarget()
                        instanceof MemberPurgeJob)
            .filter(task -> task.getExpression().equals("0 0 0 * * *"))
            .count();
    assertThat(daily).isEqualTo(1);
  }

  // 4
  @Test
  void 지우기_설정을_켜도_공고_수집은_예약되지_않는다() {
    // Given: member.purge.enabled=true, 수집 설정 없음
    // When
    List<ScheduledTask> tasks = scheduledTasks();

    // Then
    assertThat(context.getBeansOfType(BidCollectScheduler.class)).isEmpty();
    assertThat(methodRunnables(tasks)).noneMatch(r -> r.getTarget() instanceof BidCollectScheduler);
    assertThat(methodRunnables(tasks)).allMatch(r -> r.getTarget() instanceof MemberPurgeJob);
  }
}
