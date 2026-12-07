package com.ssafy.bidalarm.ai.worker;

import com.ssafy.bidalarm.ai.client.AiClient;
import com.ssafy.bidalarm.ai.mapper.AiQuestionMapper;
import java.time.Clock;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/** AI 질문 작업자 빈과 1초 주기 실행. ai.worker.enabled가 true일 때만. FR-AI-01.8 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "ai.worker.enabled", havingValue = "true")
public class AiQuestionWorkerConfig {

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
}
