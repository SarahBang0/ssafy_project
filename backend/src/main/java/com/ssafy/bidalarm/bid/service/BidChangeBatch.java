package com.ssafy.bidalarm.bid.service;

import java.util.Collection;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** 공고번호 여러 개의 변경 계산을 하나씩 돌린다 (FR-DATA-06.4). 트랜잭션은 걸지 않는다. */
@Service
public class BidChangeBatch {

  private static final Logger log = LoggerFactory.getLogger(BidChangeBatch.class);

  private final BidChangeUpdater updater;

  public BidChangeBatch(BidChangeUpdater updater) {
    this.updater = updater;
  }

  /** 공고번호마다 한 번씩 계산한다. 하나가 예외여도 ERROR 한 줄을 남기고 계속하며, 실패한 공고 수를 돌려준다. */
  public int updateAll(Collection<String> bidNos) {
    int failed = 0;
    for (String bidNo : bidNos) {
      try {
        updater.update(bidNo);
      } catch (RuntimeException e) {
        failed++;
        log.error("변경 계산 실패: {}", bidNo, e);
      }
    }
    return failed;
  }
}
