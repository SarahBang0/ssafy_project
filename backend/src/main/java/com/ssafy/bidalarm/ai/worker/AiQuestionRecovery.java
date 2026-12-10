package com.ssafy.bidalarm.ai.worker;

import com.ssafy.bidalarm.ai.mapper.AiQuestionMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** 켤 때 앞 실행에서 남은 PENDING·RUNNING을 FAILED SERVER_RESTARTED로 바꾼다. FR-AI-01.12 */
@Component
public class AiQuestionRecovery {

  private static final Logger log = LoggerFactory.getLogger(AiQuestionRecovery.class);

  private final AiQuestionMapper mapper;
  private final Clock clock;

  public AiQuestionRecovery(AiQuestionMapper mapper, Clock clock) {
    this.mapper = mapper;
    this.clock = clock;
  }

  /** 바꾼 행 수를 돌려준다. */
  public int recover() {
    LocalDateTime startedAt = LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
    int changed = mapper.failStaleOnStartup(startedAt, startedAt);
    log.info("AI 질문 복구: {}건을 SERVER_RESTARTED로 바꿈", changed);
    return changed;
  }
}
