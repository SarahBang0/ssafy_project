package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.domain.BidChangeRow;
import java.util.List;
import org.springframework.stereotype.Service;

/** 공고 하나의 변경 목록을 bid_change에 저장한다 (FR-DATA-06.2). */
@Service
public class BidChangeSaver {

  public void save(String bidNo, List<BidChangeRow> rows) {
    throw new UnsupportedOperationException("FR-DATA-06.2 미구현");
  }
}
