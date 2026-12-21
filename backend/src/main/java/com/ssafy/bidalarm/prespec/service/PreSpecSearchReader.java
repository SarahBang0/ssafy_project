package com.ssafy.bidalarm.prespec.service;

import com.ssafy.bidalarm.bid.service.SearchParams;
import com.ssafy.bidalarm.prespec.domain.PreSpec;
import com.ssafy.bidalarm.prespec.mapper.PreSpecSearchMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import org.springframework.stereotype.Service;

/** 사전규격 목록 검색. FR-BID-02.34 */
@Service
public class PreSpecSearchReader {

  private final Clock clock;
  private final PreSpecSearchMapper mapper;

  public PreSpecSearchReader(Clock clock, PreSpecSearchMapper mapper) {
    this.clock = clock;
    this.mapper = mapper;
  }

  public PreSpecSearchResult read(PreSpecSearchCondition condition) {
    LocalDateTime now = LocalDateTime.now(clock.withZone(ZoneId.of("Asia/Seoul")));
    long offset = ((long) condition.getPage() - 1) * condition.getSize();
    boolean includeClosed = condition.isIncludeClosed();
    List<String> keywords = SearchParams.toKeywords(condition.getKeyword());
    String agency = SearchParams.toAgency(condition.getAgency());
    LocalDateTime closeFromAt = SearchParams.toCloseFromAt(condition.getCloseFrom());
    LocalDateTime closeToBefore = SearchParams.toCloseToBefore(condition.getCloseTo());
    long total =
        mapper.count(
            includeClosed,
            now,
            keywords,
            agency,
            condition.getMinPrice(),
            condition.getMaxPrice(),
            closeFromAt,
            closeToBefore);
    List<PreSpec> items =
        mapper.find(
            includeClosed,
            now,
            keywords,
            agency,
            condition.getMinPrice(),
            condition.getMaxPrice(),
            closeFromAt,
            closeToBefore,
            condition.getSort(),
            condition.getSize(),
            offset);
    return new PreSpecSearchResult(total, items);
  }
}
