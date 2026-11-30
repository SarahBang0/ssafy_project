package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.mapper.HomeBidMapper;
import java.time.Clock;
import java.util.List;
import org.springframework.stereotype.Service;

/** 오늘 올라온 공고 조회. FR-BID-01.2 */
@Service
public class TodayBidReader {

  private final Clock clock;
  private final HomeBidMapper mapper;

  public TodayBidReader(Clock clock, HomeBidMapper mapper) {
    this.clock = clock;
    this.mapper = mapper;
  }

  public HomeSection read(int limit) {
    return new HomeSection(0, List.of());
  }
}
