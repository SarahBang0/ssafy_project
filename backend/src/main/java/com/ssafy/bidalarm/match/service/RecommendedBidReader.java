package com.ssafy.bidalarm.match.service;

import com.ssafy.bidalarm.bid.dto.BidSummary;
import com.ssafy.bidalarm.company.dto.CompanyConditions;
import com.ssafy.bidalarm.match.dto.RecommendedBidResult;
import com.ssafy.bidalarm.match.mapper.RecommendedBidMapper;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import org.springframework.stereotype.Service;

/** 기본 거르기를 통과한 맞춤 공고 조회 (FR-MATCH-01.1~01.3·01.9·01.19). */
@Service
public class RecommendedBidReader {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");

  private final Clock clock;
  private final RecommendedBidMapper mapper;

  public RecommendedBidReader(Clock clock, RecommendedBidMapper mapper) {
    this.clock = clock;
    this.mapper = mapper;
  }

  public RecommendedBidResult read(
      CompanyConditions conditions, RecommendedBidSort sort, int page, int size) {
    LocalDateTime now = LocalDateTime.now(clock.withZone(KST));
    LocalDateTime weekEnd =
        now.toLocalDate().with(TemporalAdjusters.next(DayOfWeek.MONDAY)).atStartOfDay();
    String negotiationCode = conditions.negotiationOnly() ? BidSummary.NEGOTIATION_CODE : null;
    long offset = ((long) page - 1) * size;
    List<List<String>> excludeWords = KeywordWords.toKeywordWords(conditions.excludeKeywords());
    Long budgetMin = conditions.budgetMin();
    Long budgetMax = conditions.budgetMax();
    List<List<String>> includeWords = KeywordWords.toKeywordWords(conditions.includeKeywords());
    List<String> categories = conditions.categories() == null ? List.of() : conditions.categories();
    return new RecommendedBidResult(
        mapper.count(
            now, negotiationCode, excludeWords, budgetMin, budgetMax, includeWords, categories),
        mapper.countClosingBefore(
            now,
            weekEnd,
            negotiationCode,
            excludeWords,
            budgetMin,
            budgetMax,
            includeWords,
            categories),
        mapper.find(
            now,
            negotiationCode,
            excludeWords,
            budgetMin,
            budgetMax,
            includeWords,
            categories,
            sort,
            size,
            offset));
  }

  public RecommendedBidResult read(CompanyConditions conditions, int page, int size) {
    return read(conditions, RecommendedBidSort.SCORE, page, size);
  }
}
