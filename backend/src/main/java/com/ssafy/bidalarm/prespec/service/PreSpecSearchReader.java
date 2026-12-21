package com.ssafy.bidalarm.prespec.service;

import com.ssafy.bidalarm.prespec.mapper.PreSpecSearchMapper;
import java.time.Clock;
import org.springframework.stereotype.Service;

/** 사전규격 목록 검색. FR-BID-02.34 */
@Service
public class PreSpecSearchReader {

  private final Clock clock;
  private final PreSpecSearchMapper mapper;

  public PreSpecSearchReader(Clock clock, PreSpecSearchMapper mapper) {
    this.clock = clock;
    this.mapper = mapper;
  }

  public PreSpecSearchResult read(PreSpecSearchCondition condition) {
    throw new UnsupportedOperationException("미구현");
  }
}
