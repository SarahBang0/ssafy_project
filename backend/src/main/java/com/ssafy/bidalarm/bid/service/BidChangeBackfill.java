package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.mapper.BidChangeMapper;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** 이미 저장된 공고의 변경 내역을 모두 계산한다 (FR-DATA-06.5). */
@Service
public class BidChangeBackfill {

  private static final Logger log = LoggerFactory.getLogger(BidChangeBackfill.class);

  private final BidChangeMapper mapper;
  private final BidChangeBatch batch;

  public BidChangeBackfill(BidChangeMapper mapper, BidChangeBatch batch) {
    this.mapper = mapper;
    this.batch = batch;
  }

  public void run() {
    List<String> bidNos = mapper.findBidNosWithMultipleOrds();
    int failed = batch.updateAll(bidNos);
    log.info("변경 내역 계산 완료: 대상 {}, 실패 {}", bidNos.size(), failed);
  }
}
