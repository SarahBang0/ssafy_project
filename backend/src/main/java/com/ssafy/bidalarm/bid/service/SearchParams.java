package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.dto.BidSummary;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** 검색 조건을 SQL 파라미터로 바꾸는 공용 변환. 공고 검색과 분류 건수가 함께 쓴다. */
public final class SearchParams {

  private SearchParams() {}

  public static List<String> toKeywords(String keyword) {
    List<String> words = new ArrayList<>();
    if (keyword == null) {
      return words;
    }
    StringBuilder word = new StringBuilder();
    for (char c : keyword.toCharArray()) {
      if (BlankText.isBlank(c)) {
        if (word.length() > 0) {
          words.add(escapeLike(word.toString()));
          word.setLength(0);
        }
      } else {
        word.append(c);
      }
    }
    if (word.length() > 0) {
      words.add(escapeLike(word.toString()));
    }
    return words;
  }

  public static String toAgency(String agency) {
    String trimmed = BlankText.trim(agency);
    return trimmed == null ? null : escapeLike(trimmed);
  }

  static String toAgencyCode(String agencyCode) {
    return BlankText.trim(agencyCode);
  }

  static String toCategory(String category) {
    return BlankText.trim(category);
  }

  static String toNegotiationCode(Boolean negotiation) {
    return Boolean.TRUE.equals(negotiation) ? BidSummary.NEGOTIATION_CODE : null;
  }

  public static LocalDateTime toCloseFromAt(LocalDate closeFrom) {
    return closeFrom == null ? null : closeFrom.atStartOfDay();
  }

  public static LocalDateTime toCloseToBefore(LocalDate closeTo) {
    return closeTo == null ? null : closeTo.plusDays(1).atStartOfDay();
  }

  private static String escapeLike(String s) {
    return s.replace("!", "!!").replace("%", "!%").replace("_", "!_");
  }
}
