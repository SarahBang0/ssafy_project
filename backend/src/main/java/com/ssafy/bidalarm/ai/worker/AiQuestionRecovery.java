package com.ssafy.bidalarm.ai.worker;

import com.ssafy.bidalarm.ai.mapper.AiQuestionMapper;
import java.time.Clock;
import org.springframework.stereotype.Component;

/** 켤 때 앞 실행에서 남은 PENDING·RUNNING을 FAILED SERVER_RESTARTED로 바꾼다. FR-AI-01.12 */
@Component
public class AiQuestionRecovery {

  private final AiQuestionMapper mapper;
  private final Clock clock;

  public AiQuestionRecovery(AiQuestionMapper mapper, Clock clock) {
    this.mapper = mapper;
    this.clock = clock;
  }

  /** 바꾼 행 수를 돌려준다. */
  public int recover() {
    throw new UnsupportedOperationException();
  }
}
