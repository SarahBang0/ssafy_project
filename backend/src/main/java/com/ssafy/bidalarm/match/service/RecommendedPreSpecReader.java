package com.ssafy.bidalarm.match.service;

import com.ssafy.bidalarm.company.dto.CompanyConditions;
import com.ssafy.bidalarm.match.dto.RecommendedPreSpecResult;
import com.ssafy.bidalarm.match.mapper.RecommendedPreSpecMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import org.springframework.stereotype.Service;

/** 맞춤 사전규격 조회 (FR-MATCH-01.6·01.20). */
@Service
public class RecommendedPreSpecReader {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");

  private final Clock clock;
  private final RecommendedPreSpecMapper mapper;

  public RecommendedPreSpecReader(Clock clock, RecommendedPreSpecMapper mapper) {
    this.clock = clock;
    this.mapper = mapper;
  }

  public RecommendedPreSpecResult read(
      CompanyConditions conditions, RecommendedPreSpecSort sort, int page, int size) {
    LocalDateTime now = LocalDateTime.now(clock.withZone(KST));
    long offset = ((long) page - 1) * size;
    List<List<String>> excludeWords = KeywordWords.toKeywordWords(conditions.excludeKeywords());
    Long budgetMin = conditions.budgetMin();
    Long budgetMax = conditions.budgetMax();
    List<List<String>> includeWords = KeywordWords.toKeywordWords(conditions.includeKeywords());
    return new RecommendedPreSpecResult(
        mapper.count(now, excludeWords, budgetMin, budgetMax, includeWords),
        mapper.find(now, excludeWords, budgetMin, budgetMax, includeWords, sort, size, offset));
  }
}
