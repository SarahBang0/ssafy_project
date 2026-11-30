package com.ssafy.bidalarm.bid.scheduler;

import com.ssafy.bidalarm.bid.service.BidCollectRound;
import org.springframework.stereotype.Component;

/** 2시간마다 수집 한 회차를 부른다 (FR-DATA-01.6). 빈 껍데기. */
@Component
public class BidCollectScheduler {

  private final BidCollectRound round;

  public BidCollectScheduler(BidCollectRound round) {
    this.round = round;
  }

  public void run() {
    throw new UnsupportedOperationException("FR-DATA-01.6 미구현");
  }
}
