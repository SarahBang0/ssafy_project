package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.dto.BidSummary;
import com.ssafy.bidalarm.bid.mapper.BidSearchMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;

/** 공고 목록 검색. FR-BID-02.1 */
@Service
public class BidSearchReader {

  private final Clock clock;
  private final BidSearchMapper mapper;

  public BidSearchReader(Clock clock, BidSearchMapper mapper) {
    this.clock = clock;
    this.mapper = mapper;
  }

  public BidSearchResult read(BidSearchCondition condition) {
    LocalDateTime now = LocalDateTime.now(clock.withZone(TodayBidReader.KST));
    long offset = ((long) condition.getPage() - 1) * condition.getSize();
    boolean includeClosed = condition.isIncludeClosed();
    List<String> keywords = toKeywords(condition.getKeyword());
    String agency = toAgency(condition.getAgency());
    Long minPrice = condition.getMinPrice();
    Long maxPrice = condition.getMaxPrice();
    String category = toCategory(condition.getCategory());
    String negotiationCode =
        Boolean.TRUE.equals(condition.getNegotiation()) ? BidSummary.NEGOTIATION_CODE : null;
    LocalDateTime closeFromAt =
        condition.getCloseFrom() == null ? null : condition.getCloseFrom().atStartOfDay();
    LocalDateTime closeToBefore =
        condition.getCloseTo() == null ? null : condition.getCloseTo().plusDays(1).atStartOfDay();
    return new BidSearchResult(
        mapper.count(
            includeClosed,
            now,
            keywords,
            agency,
            minPrice,
            maxPrice,
            closeFromAt,
            closeToBefore,
            category,
            negotiationCode),
        mapper.find(
            includeClosed,
            now,
            keywords,
            agency,
            minPrice,
            maxPrice,
            closeFromAt,
            closeToBefore,
            category,
            negotiationCode,
            condition.getSort(),
            condition.getSize(),
            offset));
  }

  private static boolean isBlank(char c) {
    return Character.isWhitespace(c) || c == '\u3000';
  }

  private static List<String> toKeywords(String keyword) {
    List<String> words = new ArrayList<>();
    if (keyword == null) {
      return words;
    }
    StringBuilder word = new StringBuilder();
    for (char c : keyword.toCharArray()) {
      if (isBlank(c)) {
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

  private static String toAgency(String agency) {
    String trimmed = trimBlank(agency);
    return trimmed == null ? null : escapeLike(trimmed);
  }

  private static String toCategory(String category) {
    return trimBlank(category);
  }

  private static String trimBlank(String s) {
    if (s == null) {
      return null;
    }
    int start = 0;
    int end = s.length();
    while (start < end && isBlank(s.charAt(start))) {
      start++;
    }
    while (end > start && isBlank(s.charAt(end - 1))) {
      end--;
    }
    return start == end ? null : s.substring(start, end);
  }

  private static String escapeLike(String s) {
    return s.replace("!", "!!").replace("%", "!%").replace("_", "!_");
  }
}
