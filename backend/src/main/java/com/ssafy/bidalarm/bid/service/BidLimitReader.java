package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.domain.BidLimits;
import com.ssafy.bidalarm.bid.mapper.BidLimitReadMapper;
import com.ssafy.bidalarm.bid.mapper.CollectLogMapper;
import java.time.LocalDateTime;
import org.springframework.stereotype.Component;

/** 공고의 지역·면허 제한 읽기 (제한 있음 / 없음 / 아직 안 받음). FR-BID-06.3 */
@Component
public class BidLimitReader {

  private final BidLimitReadMapper limitReadMapper;
  private final CollectLogMapper collectLogMapper;

  public BidLimitReader(BidLimitReadMapper limitReadMapper, CollectLogMapper collectLogMapper) {
    this.limitReadMapper = limitReadMapper;
    this.collectLogMapper = collectLogMapper;
  }

  public BidLimits read(String bidNo, String bidOrd, LocalDateTime registeredAt) {
    throw new UnsupportedOperationException("FR-BID-06.3 미구현");
  }
}
