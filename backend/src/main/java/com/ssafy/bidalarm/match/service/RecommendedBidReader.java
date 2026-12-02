package com.ssafy.bidalarm.match.service;

import com.ssafy.bidalarm.bid.dto.BidSummary;
import com.ssafy.bidalarm.company.dto.CompanyConditions;
import com.ssafy.bidalarm.match.dto.RecommendedBidResult;
import com.ssafy.bidalarm.match.mapper.RecommendedBidMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.springframework.stereotype.Service;

/** 기본 거르기를 통과한 맞춤 공고 조회 (FR-MATCH-01.1). */
@Service
public class RecommendedBidReader {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");

  private final Clock clock;
  private final RecommendedBidMapper mapper;

  public RecommendedBidReader(Clock clock, RecommendedBidMapper mapper) {
    this.clock = clock;
    this.mapper = mapper;
  }

  public RecommendedBidResult read(CompanyConditions conditions, int page, int size) {
    LocalDateTime now = LocalDateTime.now(clock.withZone(KST));
    String negotiationCode = conditions.negotiationOnly() ? BidSummary.NEGOTIATION_CODE : null;
    long offset = ((long) page - 1) * size;
    return new RecommendedBidResult(
        mapper.count(now, negotiationCode), mapper.find(now, negotiationCode, size, offset));
  }
}
