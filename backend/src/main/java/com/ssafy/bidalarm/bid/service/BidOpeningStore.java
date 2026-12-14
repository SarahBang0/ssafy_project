package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.domain.BidOpeningResult;
import com.ssafy.bidalarm.bid.domain.BidOpeningRow;
import com.ssafy.bidalarm.bid.domain.BidOpeningStatus;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;

/** 개찰결과 저장소 (빈 껍데기, FR-BID-07.2). */
@Service
public class BidOpeningStore {

  public Optional<BidOpeningResult> find(String bidNo) {
    throw new UnsupportedOperationException("FR-BID-07.2 미구현");
  }

  public void replace(
      String bidNo, BidOpeningStatus status, LocalDateTime fetchedAt, List<BidOpeningRow> rows) {
    throw new UnsupportedOperationException("FR-BID-07.2 미구현");
  }
}
