package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/** FR-AI-02.8 케이스 10: 설정 없이 뜬 앱의 기본값 (동시 2·대기 20). */
@SpringBootTest
@Timeout(120)
class BidSummaryOnOpenQueueConfigTest {

  @Autowired BidSummaryOnOpenQueue queue;

  // 10
  @Test
  void 설정_없이_뜬_앱은_동시_둘_대기_스물이다() {
    // Given 설정 없이 뜬 앱

    // When
    int concurrency = queue.concurrency();
    int queueSize = queue.queueSize();

    // Then
    assertThat(concurrency).isEqualTo(2);
    assertThat(queueSize).isEqualTo(20);
  }
}
