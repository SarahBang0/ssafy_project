package com.ssafy.bidalarm.prespec.service;

import com.ssafy.bidalarm.bid.service.BidSort;
import java.time.LocalDate;
import lombok.Getter;
import lombok.Setter;

/** 사전규격 검색 조건. FR-BID-02.34·02.35 */
@Getter
@Setter
public class PreSpecSearchCondition {

  private boolean includeClosed = false;
  private int page = 1;
  private int size = 20;
  private BidSort sort = BidSort.LATEST;
  private String keyword;
  private String agency;
  private Long minPrice;
  private Long maxPrice;
  private LocalDate closeFrom;
  private LocalDate closeTo;
}
