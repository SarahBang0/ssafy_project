package com.ssafy.bidalarm.bid.service;

import java.time.LocalDate;
import lombok.Getter;
import lombok.Setter;

/** 공고 검색 조건. FR-BID-02.1 */
@Getter
@Setter
public class BidSearchCondition {

  private boolean includeClosed = false;
  private int page = 1;
  private int size = 20;
  private BidSort sort = BidSort.LATEST;
  private String keyword;
  private String agency;
  private String agencyCode;
  private Long minPrice;
  private Long maxPrice;
  private LocalDate closeFrom;
  private LocalDate closeTo;
  private String category;
  private Boolean negotiation;
}
