package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.dto.BidChangeTimelineResponse;
import com.ssafy.bidalarm.bid.mapper.BidChangeMapper;
import com.ssafy.bidalarm.bid.mapper.BidChangeReadMapper;
import com.ssafy.bidalarm.bid.mapper.CollectLogMapper;
import org.springframework.stereotype.Service;

/** 공고 변경 타임라인 조립 (FR-BID-05.2). */
@Service
public class BidChangeTimelineService {

  private final BidNoticeFinder finder;
  private final BidChangeMapper changeMapper;
  private final BidChangeReadMapper readMapper;
  private final CollectLogMapper collectLogMapper;

  public BidChangeTimelineService(
      BidNoticeFinder finder,
      BidChangeMapper changeMapper,
      BidChangeReadMapper readMapper,
      CollectLogMapper collectLogMapper) {
    this.finder = finder;
    this.changeMapper = changeMapper;
    this.readMapper = readMapper;
    this.collectLogMapper = collectLogMapper;
  }

  public BidChangeTimelineResponse getTimeline(String bidNo) {
    throw new UnsupportedOperationException("FR-BID-05.2 미구현");
  }
}
