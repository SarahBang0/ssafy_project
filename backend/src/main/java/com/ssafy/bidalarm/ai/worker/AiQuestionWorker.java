package com.ssafy.bidalarm.ai.worker;

import com.ssafy.bidalarm.ai.client.AiClient;
import com.ssafy.bidalarm.ai.mapper.AiQuestionMapper;
import java.time.Clock;
import java.time.Duration;
import java.util.concurrent.ExecutorService;

/** AI 질문 작업자. FR-AI-01.8 (빈 껍데기, Green이 채움) */
public class AiQuestionWorker {

  public AiQuestionWorker(
      AiClient aiClient, AiQuestionMapper mapper, Clock clock, ExecutorService executor) {
    throw new UnsupportedOperationException();
  }

  /** 빈 자리(최대 3) 수만큼 PENDING을 가져가 일꾼에게 맡기고 바로 돌아온다. */
  public void runOnce() {
    throw new UnsupportedOperationException();
  }

  /** 맡긴 일이 모두 끝나면 true, 제한 시간 안에 안 끝나면 false. 테스트가 끝을 기다리는 수단. */
  public boolean awaitIdle(Duration timeout) {
    throw new UnsupportedOperationException();
  }
}
