package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.domain.BidChangeRow;
import com.ssafy.bidalarm.bid.mapper.BidChangeMapper;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 공고 하나의 변경 목록을 bid_change에 저장한다 (FR-DATA-06.2). */
@Service
public class BidChangeSaver {

  private final BidChangeMapper mapper;

  public BidChangeSaver(BidChangeMapper mapper) {
    this.mapper = mapper;
  }

  /** 저장된 목록과 순서까지 같으면 그대로 두고, 다르면 그 공고의 행을 지우고 받은 순서로 다시 넣는다. */
  @Transactional
  public void save(String bidNo, List<BidChangeRow> rows) {
    if (mapper.findByBidNo(bidNo).equals(rows)) {
      return;
    }
    mapper.deleteByBidNo(bidNo);
    for (BidChangeRow row : rows) {
      mapper.insert(bidNo, row);
    }
  }
}
