package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.mapper.BidSearchMapper;
import java.time.Clock;
import java.time.LocalDateTime;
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
    List<String> keywords = SearchParams.toKeywords(condition.getKeyword());
    String agency = SearchParams.toAgency(condition.getAgency());
    String agencyCode = SearchParams.toAgencyCode(condition.getAgencyCode());
    Long minPrice = condition.getMinPrice();
    Long maxPrice = condition.getMaxPrice();
    String category = SearchParams.toCategory(condition.getCategory());
    String negotiationCode = SearchParams.toNegotiationCode(condition.getNegotiation());
    LocalDateTime closeFromAt = SearchParams.toCloseFromAt(condition.getCloseFrom());
    LocalDateTime closeToBefore = SearchParams.toCloseToBefore(condition.getCloseTo());
    return new BidSearchResult(
        mapper.count(
            includeClosed,
            now,
            keywords,
            agency,
            agencyCode,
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
            agencyCode,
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
}
