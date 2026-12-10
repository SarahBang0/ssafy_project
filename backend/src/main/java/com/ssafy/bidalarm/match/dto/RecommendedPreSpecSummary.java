package com.ssafy.bidalarm.match.dto;

import com.ssafy.bidalarm.match.domain.ScoredPreSpec;
import com.ssafy.bidalarm.match.service.KeywordWords;
import java.time.LocalDateTime;
import java.util.List;

/** 맞춤 사전규격 카드 한 장 (PreSpecSummary 8칸 + matchedKeywords). FR-MATCH-02.4 */
public record RecommendedPreSpecSummary(
    String preSpecNo,
    String title,
    String demandAgencyName,
    Long budgetAmount,
    LocalDateTime opinionCloseAt,
    LocalDateTime registeredAt,
    String attachmentUrl,
    boolean watched,
    List<String> matchedKeywords) {

  /** includeKeywords: 공백뿐인 키워드를 뺀 원문 목록(SQL과 같은 순서). */
  public static RecommendedPreSpecSummary from(
      ScoredPreSpec p, boolean watched, List<String> includeKeywords) {
    return new RecommendedPreSpecSummary(
        p.getPreSpecNo(),
        p.getTitle(),
        p.getDemandAgencyName(),
        p.getBudgetAmount(),
        p.getOpinionCloseAt(),
        p.getRegisteredAt(),
        p.getSpecDocUrl(),
        watched,
        KeywordWords.matchedKeywords(p.getMatchFlags(), includeKeywords));
  }
}
