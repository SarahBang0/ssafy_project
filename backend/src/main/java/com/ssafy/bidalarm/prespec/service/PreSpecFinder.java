package com.ssafy.bidalarm.prespec.service;

import com.ssafy.bidalarm.prespec.domain.CleanedPreSpec;
import com.ssafy.bidalarm.prespec.mapper.PreSpecMapper;
import org.springframework.stereotype.Service;

/** 사전규격 상세 조회 (입력 정리·404). FR-PRESPEC-01.1 */
@Service
public class PreSpecFinder {

  private final PreSpecMapper mapper;

  public PreSpecFinder(PreSpecMapper mapper) {
    this.mapper = mapper;
  }

  public CleanedPreSpec find(String preSpecNo) {
    throw new UnsupportedOperationException("FR-PRESPEC-01.1 미구현");
  }
}
