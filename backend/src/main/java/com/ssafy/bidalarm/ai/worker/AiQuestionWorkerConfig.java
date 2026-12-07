package com.ssafy.bidalarm.ai.worker;

import com.ssafy.bidalarm.ai.client.AiClient;
import com.ssafy.bidalarm.ai.mapper.AiQuestionMapper;
import java.time.Clock;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * AI 질문 작업자 빈과 1초 주기 실행. ai.worker.enabled가 true일 때만. FR-AI-01.8
 *
 * <p>작업자를 만들기 전에 복구를 한 번 돌린다. 복구가 실패해도 작업자는 켠다. FR-AI-01.12, 정한 것 54
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "ai.worker.enabled", havingValue = "true")
public class AiQuestionWorkerConfig {

  private static final Logger log = LoggerFactory.getLogger(AiQuestionWorkerConfig.class);

  @Bean(destroyMethod = "shutdown")
  public ExecutorService aiQuestionExecutor() {
    return Executors.newFixedThreadPool(AiQuestionWorker.MAX_CONCURRENT);
  }

  @Bean
  public AiQuestionWorker aiQuestionWorker(
      AiClient aiClient,
      AiQuestionMapper mapper,
      Clock clock,
      ExecutorService aiQuestionExecutor,
      AiQuestionRecovery recovery) {
    try {
      recovery.recover();
    } catch (RuntimeException e) {
      log.error("AI 질문 복구 실패, 작업자는 그대로 켠다: {}", e.getClass().getSimpleName());
    }
    return new AiQuestionWorker(aiClient, mapper, clock, aiQuestionExecutor);
  }

  /** 앞 돌기가 끝난 뒤 1초 쉬고 다시 돈다. */
  @Bean
  public AiQuestionWorkerJob aiQuestionWorkerJob(AiQuestionWorker worker) {
    return new AiQuestionWorkerJob(worker);
  }

  /** 스케줄 진입점. */
  public static class AiQuestionWorkerJob {
    private final AiQuestionWorker worker;

    AiQuestionWorkerJob(AiQuestionWorker worker) {
      this.worker = worker;
    }

    @Scheduled(fixedDelay = 1000)
    public void tick() {
      worker.runOnce();
    }
  }

  /**
   * 켤 때 7일 지난 질문을 한 번 정리하고, 매일 00:00에 다시 정리하는 Job. FR-AI-01.10
   *
   * <p>정리가 실패해도 Job은 만든다. 정한 것 55
   */
  @Bean
  public AiQuestionCleanupJob aiQuestionCleanupJob(AiQuestionCleanup cleanup) {
    runCleanup(cleanup);
    return new AiQuestionCleanupJob(cleanup);
  }

  private static void runCleanup(AiQuestionCleanup cleanup) {
    try {
      cleanup.cleanup();
    } catch (RuntimeException e) {
      log.error("AI 질문 정리 실패: {}", e.getClass().getSimpleName());
    }
  }

  /** 정리 스케줄 진입점. */
  public static class AiQuestionCleanupJob {
    private final AiQuestionCleanup cleanup;

    AiQuestionCleanupJob(AiQuestionCleanup cleanup) {
      this.cleanup = cleanup;
    }

    /** 매일 서울 00:00. 예외로 스케줄 스레드가 멈추지 않게 막는다. 정한 것 55 */
    @Scheduled(cron = "0 0 0 * * *", zone = "Asia/Seoul")
    public void cleanDaily() {
      runCleanup(cleanup);
    }
  }
}
