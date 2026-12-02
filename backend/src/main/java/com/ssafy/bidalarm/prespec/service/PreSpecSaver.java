package com.ssafy.bidalarm.prespec.service;

import com.ssafy.bidalarm.prespec.domain.CleanedPreSpec;
import com.ssafy.bidalarm.prespec.mapper.PreSpecMapper;
import java.time.Clock;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PreSpecSaver {

  private final PreSpecMapper mapper;
  private final Clock clock;

  public PreSpecSaver(PreSpecMapper mapper, Clock clock) {
    this.mapper = mapper;
    this.clock = clock;
  }

  @Transactional
  public PreSpecSaveResult save(List<CleanedPreSpec> preSpecs) {
    throw new UnsupportedOperationException("FR-DATA-09.4 미구현");
  }
}
