package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.mapper.BidChangeMapper;
import org.springframework.stereotype.Service;

/** 이미 저장된 공고의 변경 내역을 모두 계산한다 (FR-DATA-06.5). */
@Service
public class BidChangeBackfill {

  private final BidChangeMapper mapper;
  private final BidChangeBatch batch;

  public BidChangeBackfill(BidChangeMapper mapper, BidChangeBatch batch) {
    this.mapper = mapper;
    this.batch = batch;
  }

  public void run() {
    throw new UnsupportedOperationException("FR-DATA-06.5 미구현");
  }
}
