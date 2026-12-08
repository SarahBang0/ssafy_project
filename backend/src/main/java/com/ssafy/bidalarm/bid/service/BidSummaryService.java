package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.ai.client.AiClient;
import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.mapper.BidSummaryMapper;
import java.time.Clock;
import org.springframework.stereotype.Service;

/** 공고 한 건의 3줄 요약을 만들어 저장한다. FR-AI-02.3 */
@Service
public class BidSummaryService {

  public BidSummaryService(
      BidSummaryMapper mapper,
      BidSummaryInputBuilder inputBuilder,
      BidLimitReader limitReader,
      AiClient aiClient,
      Clock clock) {}

  public BidSummaryResult make(BidNotice notice) {
    throw new UnsupportedOperationException("FR-AI-02.3 미구현");
  }
}
