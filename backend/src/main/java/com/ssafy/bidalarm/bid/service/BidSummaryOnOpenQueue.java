package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** 상세를 열 때 요약 만들기 대기열. FR-AI-02.8 (껍데기, 아직 구현 전) */
@Component
public class BidSummaryOnOpenQueue {

  public enum SubmitResult {
    ACCEPTED,
    FULL
  }

  @Autowired
  public BidSummaryOnOpenQueue(
      BidSummaryService service,
      @Value("${ai.summary.on-open.concurrency:2}") int concurrency,
      @Value("${ai.summary.on-open.queue-size:20}") int queueSize) {}

  public SubmitResult submit(BidNotice notice) {
    return SubmitResult.ACCEPTED;
  }

  public int concurrency() {
    return 0;
  }

  public int queueSize() {
    return 0;
  }
}
