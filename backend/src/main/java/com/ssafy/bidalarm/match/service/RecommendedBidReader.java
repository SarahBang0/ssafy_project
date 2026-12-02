package com.ssafy.bidalarm.match.service;

import com.ssafy.bidalarm.bid.dto.BidSummary;
import com.ssafy.bidalarm.company.dto.CompanyConditions;
import com.ssafy.bidalarm.match.dto.RecommendedBidResult;
import com.ssafy.bidalarm.match.mapper.RecommendedBidMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;

/** 기본 거르기를 통과한 맞춤 공고 조회 (FR-MATCH-01.1~01.3·01.9). */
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
    String negotiationCode = conditions.negotiationOnly() ? BidSummary.NEGOTIATION_CODE : null;
    long offset = ((long) page - 1) * size;
    List<List<String>> excludeWords = toKeywordWords(conditions.excludeKeywords());
    Long budgetMin = conditions.budgetMin();
    Long budgetMax = conditions.budgetMax();
    List<List<String>> includeWords = toKeywordWords(conditions.includeKeywords());
    List<String> categories = conditions.categories() == null ? List.of() : conditions.categories();
    int budgetScore = budgetMin != null || budgetMax != null ? 1 : 0;
    return new RecommendedBidResult(
        mapper.count(now, negotiationCode, excludeWords, budgetMin, budgetMax),
        mapper.find(
            now,
            negotiationCode,
            excludeWords,
            budgetMin,
            budgetMax,
            includeWords,
            categories,
            budgetScore,
            sort,
            size,
            offset));
  }

  public RecommendedBidResult read(CompanyConditions conditions, int page, int size) {
    return read(conditions, RecommendedBidSort.SCORE, page, size);
  }

  private static List<List<String>> toKeywordWords(List<String> keywords) {
    List<List<String>> result = new ArrayList<>();
    if (keywords == null) {
      return result;
    }
    for (String keyword : keywords) {
      List<String> words = new ArrayList<>();
      for (String word : keyword.split(" ")) {
        if (!word.isEmpty()) {
          words.add(escapeLike(word));
        }
      }
      if (!words.isEmpty()) {
        result.add(words);
      }
    }
    return result;
  }

  private static String escapeLike(String s) {
    return s.replace("!", "!!").replace("%", "!%").replace("_", "!_");
  }
}
