package com.ssafy.bidalarm.match.service;

import com.ssafy.bidalarm.company.dto.CompanyConditions;
import com.ssafy.bidalarm.match.dto.RecommendedPreSpecResult;
import com.ssafy.bidalarm.match.mapper.RecommendedPreSpecMapper;
import java.time.Clock;
import java.util.List;
import org.springframework.stereotype.Service;

/** 맞춤 사전규격 조회 (FR-MATCH-01.6). */
@Service
public class RecommendedPreSpecReader {

  public RecommendedPreSpecReader(Clock clock, RecommendedPreSpecMapper mapper) {}

  public RecommendedPreSpecResult read(CompanyConditions conditions, int page, int size) {
    return new RecommendedPreSpecResult(0, List.of());
  }
}
