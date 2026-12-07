package com.ssafy.bidalarm.ai.worker;

import com.ssafy.bidalarm.ai.client.AiClient;
import com.ssafy.bidalarm.ai.mapper.AiQuestionMapper;
import com.ssafy.bidalarm.prespec.mapper.PreSpecChecklistMapper;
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
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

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

  @Bean(name = "aiQuestionWorker")
  public AiQuestionWorker aiQuestionWorkerWithChecklist(
      AiClient aiClient,
      AiQuestionMapper mapper,
      Clock clock,
      ExecutorService aiQuestionExecutor,
      AiQuestionRecovery recovery,
      PreSpecChecklistMapper checklistMapper,
      PlatformTransactionManager transactionManager) {
    return aiQuestionWorker(
        aiClient,
        mapper,
        clock,
        aiQuestionExecutor,
        recovery,
        checklistMapper,
        new TransactionTemplate(transactionManager));
  }

  /** 복구만 돌리고 질문 CHAT 전용 작업자를 만든다 (FR-AI-01.12 복구 테스트가 쓰는 모양). */
  public AiQuestionWorker aiQuestionWorker(
      AiClient aiClient,
      AiQuestionMapper mapper,
      Clock clock,
      ExecutorService aiQuestionExecutor,
      AiQuestionRecovery recovery) {
    return aiQuestionWorker(aiClient, mapper, clock, aiQuestionExecutor, recovery, null, null);
  }

  private AiQuestionWorker aiQuestionWorker(
      AiClient aiClient,
      AiQuestionMapper mapper,
      Clock clock,
      ExecutorService aiQuestionExecutor,
      AiQuestionRecovery recovery,
      PreSpecChecklistMapper checklistMapper,
      TransactionTemplate transactionTemplate) {
    try {
      recovery.recover();
    } catch (RuntimeException e) {
      log.error("AI 질문 복구 실패, 작업자는 그대로 켠다: {}", e.getClass().getSimpleName());
    }
    return checklistMapper == null
        ? new AiQuestionWorker(aiClient, mapper, clock, aiQuestionExecutor)
        : new AiQuestionWorker(
            aiClient, mapper, clock, aiQuestionExecutor, checklistMapper, transactionTemplate);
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
}
