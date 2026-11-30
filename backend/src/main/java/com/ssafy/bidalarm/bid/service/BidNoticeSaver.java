package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.domain.CleanedBidNotice;
import com.ssafy.bidalarm.bid.mapper.BidNoticeMapper;
import java.time.Clock;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 정제된 공고를 (공고번호, 차수)로 중복 없이 저장한다 (FR-DATA-01.4). */
@Service
public class BidNoticeSaver {

  private final BidNoticeMapper mapper;
  private final Clock clock;

  public BidNoticeSaver(BidNoticeMapper mapper, Clock clock) {
    this.mapper = mapper;
    this.clock = clock;
  }

  @Transactional
  public SaveResult save(List<CleanedBidNotice> notices) {
    throw new UnsupportedOperationException("FR-DATA-01.4 미구현");
  }
}
