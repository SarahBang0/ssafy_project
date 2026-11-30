package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.mapper.HomeBidMapper;
import java.time.Clock;
import java.util.List;
import org.springframework.stereotype.Service;

/** 마감 임박(D-3 이내) 공고 조회. FR-BID-01.3 */
@Service
public class ClosingSoonBidReader {

  private final Clock clock;
  private final HomeBidMapper mapper;

  public ClosingSoonBidReader(Clock clock, HomeBidMapper mapper) {
    this.clock = clock;
    this.mapper = mapper;
  }

  public HomeSection read(int limit) {
    return new HomeSection(0, List.of());
  }
}
