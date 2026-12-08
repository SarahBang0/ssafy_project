package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.domain.BidLimits;
import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.domain.BidSummaryInput;
import org.springframework.stereotype.Component;

/** 공고·제한 정보로 AI 요약 입력을 만든다. FR-AI-02.2 */
@Component
public class BidSummaryInputBuilder {

  public BidSummaryInput build(BidNotice notice, BidLimits limits) {
    throw new UnsupportedOperationException("FR-AI-02.2 미구현");
  }
}
