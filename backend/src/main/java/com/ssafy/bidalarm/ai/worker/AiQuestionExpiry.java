package com.ssafy.bidalarm.ai.worker;

import com.ssafy.bidalarm.ai.mapper.AiQuestionMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** 접수한 지 5분이 지난 PENDING·RUNNING 질문을 FAILED AI_TIMEOUT으로 바꾼다. FR-AI-01.20 */
@Component
public class AiQuestionExpiry {

  private static final Logger log = LoggerFactory.getLogger(AiQuestionExpiry.class);

  private final AiQuestionMapper mapper;
  private final Clock clock;

  public AiQuestionExpiry(AiQuestionMapper mapper, Clock clock) {
    this.mapper = mapper;
    this.clock = clock;
  }

  /** 바꾼 행 수를 돌려준다. */
  public int expire() {
    LocalDateTime now = LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
    int changed = mapper.failStaleCreatedAtOrBefore(now.minusMinutes(5), now);
    log.info("AI 질문 만료 {}건", changed);
    return changed;
  }
}
