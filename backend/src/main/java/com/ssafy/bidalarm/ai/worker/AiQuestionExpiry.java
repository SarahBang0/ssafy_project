package com.ssafy.bidalarm.ai.worker;

import com.ssafy.bidalarm.ai.mapper.AiQuestionMapper;
import java.time.Clock;
import org.springframework.stereotype.Component;

/** 접수한 지 5분이 지난 PENDING·RUNNING 질문을 FAILED AI_TIMEOUT으로 바꾼다. FR-AI-01.20 (빈 껍데기) */
@Component
public class AiQuestionExpiry {

  @SuppressWarnings("unused")
  private final AiQuestionMapper mapper;

  @SuppressWarnings("unused")
  private final Clock clock;

  public AiQuestionExpiry(AiQuestionMapper mapper, Clock clock) {
    this.mapper = mapper;
    this.clock = clock;
  }

  /** 바꾼 행 수를 돌려준다. */
  public int expire() {
    return 0;
  }
}
