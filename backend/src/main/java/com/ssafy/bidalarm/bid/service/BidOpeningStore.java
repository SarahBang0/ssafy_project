package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.domain.BidOpeningHead;
import com.ssafy.bidalarm.bid.domain.BidOpeningResult;
import com.ssafy.bidalarm.bid.domain.BidOpeningRow;
import com.ssafy.bidalarm.bid.domain.BidOpeningStatus;
import com.ssafy.bidalarm.bid.mapper.BidOpeningMapper;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 개찰결과 저장소 (FR-BID-07.2). */
@Service
@RequiredArgsConstructor
public class BidOpeningStore {

  private final BidOpeningMapper mapper;

  public Optional<BidOpeningResult> find(String bidNo) {
    BidOpeningHead head = mapper.findHead(bidNo);
    if (head == null) {
      return Optional.empty();
    }
    return Optional.of(
        new BidOpeningResult(head.status(), head.fetchedAt(), mapper.findRows(head.id())));
  }

  /** 그 공고의 저장분을 통째로 바꾼다. 한 트랜잭션이라 중간에 실패하면 이전 저장분이 남는다. */
  @Transactional
  public void replace(
      String bidNo, BidOpeningStatus status, LocalDateTime fetchedAt, List<BidOpeningRow> rows) {
    mapper.deleteHead(bidNo);
    mapper.insertHead(bidNo, status.name(), fetchedAt);
    long resultId = mapper.findHead(bidNo).id();
    for (int seq = 0; seq < rows.size(); seq++) {
      mapper.insertRow(resultId, seq, rows.get(seq));
    }
  }
}
