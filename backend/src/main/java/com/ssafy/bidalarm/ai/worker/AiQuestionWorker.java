package com.ssafy.bidalarm.ai.worker;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.ai.client.AiAnswer;
import com.ssafy.bidalarm.ai.client.AiCallException;
import com.ssafy.bidalarm.ai.client.AiChecklist;
import com.ssafy.bidalarm.ai.client.AiClient;
import com.ssafy.bidalarm.ai.client.AiQualification;
import com.ssafy.bidalarm.ai.dto.AiQuestionTask;
import com.ssafy.bidalarm.ai.dto.AiTargetSnapshot;
import com.ssafy.bidalarm.ai.mapper.AiQuestionMapper;
import com.ssafy.bidalarm.bid.dto.BidQualificationResponse;
import com.ssafy.bidalarm.bid.service.BidQualificationService;
import com.ssafy.bidalarm.company.dto.CompanyProfile;
import com.ssafy.bidalarm.company.service.CompanyProfileService;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.prespec.mapper.PreSpecChecklistMapper;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.support.TransactionTemplate;

/** AI 질문 작업자. PENDING 질문을 동시에 3개까지 AI 서버에 맡긴다. FR-AI-01.8 */
public class AiQuestionWorker {

  private static final Logger log = LoggerFactory.getLogger(AiQuestionWorker.class);
  static final int MAX_CONCURRENT = 3;
  private static final String AI_FAILED = "AI_FAILED";
  private static final String TARGET_NOT_FOUND = "TARGET_NOT_FOUND";
  private static final ObjectMapper JSON = new ObjectMapper();

  private final AiClient aiClient;
  private final AiQuestionMapper mapper;
  private final Clock clock;
  private final ExecutorService executor;
  private final PreSpecChecklistMapper checklistMapper;
  private final TransactionTemplate transactionTemplate;
  private final CompanyProfileService profileService;
  private final BidQualificationService qualificationService;
  private final Semaphore slots = new Semaphore(MAX_CONCURRENT);

  public AiQuestionWorker(
      AiClient aiClient, AiQuestionMapper mapper, Clock clock, ExecutorService executor) {
    this.aiClient = aiClient;
    this.mapper = mapper;
    this.clock = clock;
    this.executor = executor;
    this.checklistMapper = null;
    this.transactionTemplate = null;
    this.profileService = null;
    this.qualificationService = null;
  }

  /** FR-PRESPEC-02.5: 준비할 것(CHECKLIST) 저장까지 맡는 생성자. */
  public AiQuestionWorker(
      AiClient aiClient,
      AiQuestionMapper mapper,
      Clock clock,
      ExecutorService executor,
      PreSpecChecklistMapper checklistMapper,
      TransactionTemplate transactionTemplate) {
    this.aiClient = aiClient;
    this.mapper = mapper;
    this.clock = clock;
    this.executor = executor;
    this.checklistMapper = checklistMapper;
    this.transactionTemplate = transactionTemplate;
    this.profileService = null;
    this.qualificationService = null;
  }

  /** FR-BID-06.8: 자격 설명(QUALIFICATION)까지 맡는 생성자. */
  public AiQuestionWorker(
      AiClient aiClient,
      AiQuestionMapper mapper,
      Clock clock,
      ExecutorService executor,
      PreSpecChecklistMapper checklistMapper,
      TransactionTemplate transactionTemplate,
      CompanyProfileService profileService,
      BidQualificationService qualificationService) {
    this.aiClient = aiClient;
    this.mapper = mapper;
    this.clock = clock;
    this.executor = executor;
    this.checklistMapper = checklistMapper;
    this.transactionTemplate = transactionTemplate;
    this.profileService = profileService;
    this.qualificationService = qualificationService;
  }

  /** 빈 자리(최대 3) 수만큼 PENDING을 가져가 일꾼에게 맡기고 바로 돌아온다. */
  public void runOnce() {
    int free = slots.availablePermits();
    if (free <= 0) {
      return;
    }
    List<AiQuestionTask> pending = mapper.findPending(free);
    for (AiQuestionTask task : pending) {
      if (!slots.tryAcquire()) {
        return;
      }
      try {
        if (mapper.claim(task.id(), now()) != 1) {
          slots.release();
          continue;
        }
        executor.execute(() -> work(task));
      } catch (RuntimeException e) {
        slots.release();
        log.warn("AI 질문 맡기기 실패 id={}", task.id(), e);
      }
    }
  }

  /** 맡긴 일이 모두 끝나면 true, 제한 시간 안에 안 끝나면 false. 테스트가 끝을 기다리는 수단. */
  public boolean awaitIdle(Duration timeout) {
    try {
      if (slots.tryAcquire(MAX_CONCURRENT, timeout.toNanos(), TimeUnit.NANOSECONDS)) {
        slots.release(MAX_CONCURRENT);
        return true;
      }
      return false;
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      return false;
    }
  }

  private void work(AiQuestionTask task) {
    try {
      try {
        if ("CHECKLIST".equals(task.task())) {
          workChecklist(task);
          return;
        }
        if ("QUALIFICATION".equals(task.task())) {
          workQualification(task);
          return;
        }
        AiAnswer answer = aiClient.ask(task.targetType(), task.targetNo(), task.question());
        Optional<AiTargetSnapshot> snapshot =
            mapper.findTargetSnapshot(task.targetType(), task.targetNo());
        if (snapshot.isEmpty()) {
          mapper.markFailed(task.id(), TARGET_NOT_FOUND, now());
        } else {
          mapper.markDone(
              task.id(),
              JSON.writeValueAsString(answer),
              snapshot.get().collectedAt(),
              snapshot.get().canceled(),
              now());
        }
      } catch (AiCallException e) {
        mapper.markFailed(task.id(), e.code().name(), now());
      }
    } catch (Exception e) {
      log.warn(
          "AI 질문 처리 중 예외: id={} task={} error={}",
          task.id(),
          task.task(),
          e.getClass().getSimpleName());
      fallbackFailed(task);
    } finally {
      slots.release();
    }
  }

  /** 회사 프로필과 06.4 서버 판정을 AI 서버에 보내 자격 설명을 받는다. */
  private void workQualification(AiQuestionTask task) throws Exception {
    if (profileService == null || qualificationService == null) {
      mapper.markFailed(task.id(), AI_FAILED, now());
      return;
    }
    Map<String, Object> profile;
    Map<String, Object> judgement;
    try {
      CompanyProfile p = profileService.getProfile(task.memberId());
      profile = new LinkedHashMap<>();
      profile.put("scale", p.scale());
      profile.put("directProduction", p.directProduction());
      profile.put("directProductionItems", p.directProductionItems());
      profile.put("region", p.region());
      profile.put("licenses", p.licenses());
      profile.put("industry", p.industry());
      BidQualificationResponse q =
          qualificationService.getQualification(task.memberId(), task.targetNo());
      judgement = new LinkedHashMap<>();
      judgement.put("region", q.region());
      judgement.put("license", q.license());
    } catch (BusinessException e) {
      mapper.markFailed(
          task.id(),
          e.getErrorCode() == ErrorCode.BID_NOT_FOUND ? TARGET_NOT_FOUND : AI_FAILED,
          now());
      return;
    }
    AiQualification result = aiClient.qualification(task.targetNo(), profile, judgement);
    Optional<AiTargetSnapshot> snapshot =
        mapper.findTargetSnapshot(task.targetType(), task.targetNo());
    if (snapshot.isEmpty()) {
      mapper.markFailed(task.id(), TARGET_NOT_FOUND, now());
      return;
    }
    mapper.markDone(
        task.id(),
        JSON.writeValueAsString(result),
        snapshot.get().collectedAt(),
        snapshot.get().canceled(),
        now());
  }

  /** 질문 DONE과 저장본 upsert를 한 트랜잭션에. 저장이 실패하면 둘 다 되돌린다. */
  private void workChecklist(AiQuestionTask task) throws Exception {
    AiChecklist checklist = aiClient.checklist(task.targetNo());
    Optional<AiTargetSnapshot> snapshot =
        mapper.findTargetSnapshot(task.targetType(), task.targetNo());
    if (snapshot.isEmpty()) {
      mapper.markFailed(task.id(), TARGET_NOT_FOUND, now());
      return;
    }
    String answerJson = JSON.writeValueAsString(checklist);
    String resultJson = null;
    if (checklist.docNotice() == null
        && checklist.sections().stream().anyMatch(s -> !s.items().isEmpty())) {
      Map<String, Object> result = new LinkedHashMap<>();
      result.put("sections", checklist.sections());
      result.put("citations", checklist.citations());
      result.put("notice", checklist.notice());
      resultJson = JSON.writeValueAsString(result);
    }
    String toSave = resultJson;
    transactionTemplate.executeWithoutResult(
        status -> {
          mapper.markDone(
              task.id(),
              answerJson,
              snapshot.get().collectedAt(),
              snapshot.get().canceled(),
              now());
          if (toSave != null) {
            checklistMapper.upsert(task.targetNo(), toSave, now());
          }
        });
  }

  /** 예상 못 한 오류(저장 오류 포함)는 AI_FAILED로 한 번 더 적고, 그것도 안 되면 로그만 남긴다. */
  private void fallbackFailed(AiQuestionTask task) {
    try {
      mapper.markFailed(task.id(), AI_FAILED, now());
    } catch (RuntimeException e) {
      log.error("AI 질문 실패 상태 저장 실패 id={}", task.id());
    }
  }

  private LocalDateTime now() {
    return LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
  }
}
