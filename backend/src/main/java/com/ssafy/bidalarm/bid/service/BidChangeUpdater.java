package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.mapper.BidChangeMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/** 공고 하나의 변경 목록을 계산해 저장한다 (FR-DATA-06.3). */
@Service
public class BidChangeUpdater {

  public BidChangeUpdater(
      BidChangeMapper mapper,
      BidChangeAttachmentNames attachmentNames,
      BidChangeCalculator calculator,
      BidChangeSaver saver,
      TransactionTemplate transactionTemplate) {}

  public void update(String bidNo) {
    throw new UnsupportedOperationException("FR-DATA-06.3 미구현");
  }
}
