package com.ssafy.bidalarm.ai.worker;

import com.ssafy.bidalarm.ai.client.AiClient;
import com.ssafy.bidalarm.ai.mapper.AiQuestionMapper;
import com.ssafy.bidalarm.bid.service.BidQualificationService;
import com.ssafy.bidalarm.company.service.CompanyProfileService;
import com.ssafy.bidalarm.prespec.mapper.PreSpecChecklistMapper;
import java.time.Clock;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.task.ThreadPoolTaskSchedulerBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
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

  /**
   * 작업자·만료 전용 예약 스레드. 수집이 기본 스레드를 오래 잡아도 질문이 처리된다. BUG-1818
   *
   * <p>defaultCandidate = false가 없으면 Boot 기본 taskScheduler가 만들어지지 않아 수집까지 이 풀에서 돈다.
   */
  @Bean(defaultCandidate = false)
  public ThreadPoolTaskScheduler aiQuestionTaskScheduler(ThreadPoolTaskSchedulerBuilder builder) {
    return builder.poolSize(2).threadNamePrefix("ai-question-").build();
  }

  @Bean(name = "aiQuestionWorker")
  public AiQuestionWorker aiQuestionWorkerWithChecklist(
      AiClient aiClient,
      AiQuestionMapper mapper,
      Clock clock,
      ExecutorService aiQuestionExecutor,
      AiQuestionRecovery recovery,
      PreSpecChecklistMapper checklistMapper,
      PlatformTransactionManager transactionManager,
      CompanyProfileService profileService,
      BidQualificationService qualificationService) {
    return aiQuestionWorker(
        aiClient,
        mapper,
        clock,
        aiQuestionExecutor,
        recovery,
        checklistMapper,
        new TransactionTemplate(transactionManager),
        profileService,
        qualificationService);
  }

  /** 복구만 돌리고 질문 CHAT 전용 작업자를 만든다 (FR-AI-01.12 복구 테스트가 쓰는 모양). */
  public AiQuestionWorker aiQuestionWorker(
      AiClient aiClient,
      AiQuestionMapper mapper,
      Clock clock,
      ExecutorService aiQuestionExecutor,
      AiQuestionRecovery recovery) {
    return aiQuestionWorker(
        aiClient, mapper, clock, aiQuestionExecutor, recovery, null, null, null, null);
  }

  private AiQuestionWorker aiQuestionWorker(
      AiClient aiClient,
      AiQuestionMapper mapper,
      Clock clock,
      ExecutorService aiQuestionExecutor,
      AiQuestionRecovery recovery,
      PreSpecChecklistMapper checklistMapper,
      TransactionTemplate transactionTemplate,
      CompanyProfileService profileService,
      BidQualificationService qualificationService) {
    try {
      recovery.recover();
    } catch (RuntimeException e) {
      log.error("AI 질문 복구 실패, 작업자는 그대로 켠다: {}", e.getClass().getSimpleName());
    }
    return checklistMapper == null
        ? new AiQuestionWorker(aiClient, mapper, clock, aiQuestionExecutor)
        : new AiQuestionWorker(
            aiClient,
            mapper,
            clock,
            aiQuestionExecutor,
            checklistMapper,
            transactionTemplate,
            profileService,
            qualificationService);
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

    @Scheduled(fixedDelay = 1000, scheduler = "aiQuestionTaskScheduler")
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

  /** 오래 걸린 질문 풀기 Job. FR-AI-01.20 (빈 껍데기) */
  @Bean
  public AiQuestionExpiryJob aiQuestionExpiryJob(AiQuestionExpiry expiry) {
    return new AiQuestionExpiryJob(expiry);
  }

  /** 만료 스케줄 진입점. FR-AI-01.20 */
  public static class AiQuestionExpiryJob {
    private final AiQuestionExpiry expiry;

    AiQuestionExpiryJob(AiQuestionExpiry expiry) {
      this.expiry = expiry;
    }

    /** 앞 돌기가 끝난 뒤 1분 쉬고 다시 돈다. 예외로 스케줄 스레드가 멈추지 않게 막는다. */
    @Scheduled(fixedDelay = 60000, scheduler = "aiQuestionTaskScheduler")
    public void expireStale() {
      try {
        expiry.expire();
      } catch (RuntimeException e) {
        log.error("AI 질문 만료 실패: {}", e.getClass().getSimpleName());
      }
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
