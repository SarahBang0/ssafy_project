package com.ssafy.bidalarm.match.service;

import com.ssafy.bidalarm.company.dto.CompanyConditions;
import com.ssafy.bidalarm.match.dto.RecommendedBidResult;
import com.ssafy.bidalarm.match.mapper.RecommendedBidMapper;
import java.time.Clock;
import org.springframework.stereotype.Service;

/** 기본 거르기를 통과한 맞춤 공고 조회 (FR-MATCH-01.1). 빈 껍데기. */
@Service
public class RecommendedBidReader {

  public RecommendedBidReader(Clock clock, RecommendedBidMapper mapper) {}

  public RecommendedBidResult read(CompanyConditions conditions, int page, int size) {
    throw new UnsupportedOperationException("FR-MATCH-01.1 미구현");
  }
}
