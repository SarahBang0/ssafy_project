package com.ssafy.bidalarm.bid.service;

import java.util.Collection;
import org.springframework.stereotype.Service;

/** 공고번호 여러 개의 변경 계산을 하나씩 돌린다 (FR-DATA-06.4). 껍데기: 구현은 Green에서. */
@Service
public class BidChangeBatch {

  private final BidChangeUpdater updater;

  public BidChangeBatch(BidChangeUpdater updater) {
    this.updater = updater;
  }

  /** 공고번호마다 한 번씩 계산한다. 하나가 예외여도 ERROR 한 줄을 남기고 계속하며, 실패한 공고 수를 돌려준다. */
  public int updateAll(Collection<String> bidNos) {
    throw new UnsupportedOperationException("FR-DATA-06.4 미구현");
  }
}
