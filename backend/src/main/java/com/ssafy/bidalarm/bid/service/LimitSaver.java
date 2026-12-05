package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.domain.CleanedLimits;
import java.time.Clock;
import org.springframework.stereotype.Service;

/** 정제한 지역·면허 제한을 저장한다 (FR-DATA-07.4). */
@Service
public class LimitSaver {

  private final Clock clock;

  public LimitSaver(Clock clock) {
    this.clock = clock;
  }

  public LimitSaveResult save(CleanedLimits limits) {
    throw new UnsupportedOperationException("FR-DATA-07.4 미구현");
  }
}
