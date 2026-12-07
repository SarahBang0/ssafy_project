package com.ssafy.bidalarm.ai.worker;

import com.ssafy.bidalarm.ai.mapper.AiQuestionMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** 만든 지 7일(168시간)이 지난 AI 질문을 지운다. FR-AI-01.10 */
@Component
public class AiQuestionCleanup {

  private static final Logger log = LoggerFactory.getLogger(AiQuestionCleanup.class);

  private final AiQuestionMapper mapper;
  private final Clock clock;

  public AiQuestionCleanup(AiQuestionMapper mapper, Clock clock) {
    this.mapper = mapper;
    this.clock = clock;
  }

  /** 지운 행 수를 돌려준다. */
  public int cleanup() {
    LocalDateTime now = LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
    int deleted = mapper.deleteCreatedAtOrBefore(now.minusHours(168));
    log.info("AI 질문 정리: {}건 삭제", deleted);
    return deleted;
  }
}
