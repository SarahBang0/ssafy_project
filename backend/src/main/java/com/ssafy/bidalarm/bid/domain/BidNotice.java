package com.ssafy.bidalarm.bid.domain;

import java.time.LocalDateTime;
import lombok.Getter;

/** bid_notice 한 행 (raw_json 제외). MyBatis가 필드에 직접 채운다. */
@Getter
public class BidNotice {
  private Long id;
  private String bidNo;
  private String bidOrd;
  private BidStatus status;
  private String noticeKind;
  private Boolean isRenotice;
  private String prevBidNo;
  private String title;
  private String demandAgencyCode;
  private String demandAgencyName;
  private String noticeAgencyCode;
  private String noticeAgencyName;
  private Long estimatedPrice;
  private Long budgetAmount;
  private LocalDateTime noticedAt;
  private LocalDateTime closeAt;
  private LocalDateTime openAt;
  private LocalDateTime registeredAt;
  private String contractMethod;
  private String awardMethodCode;
  private String awardMethodName;
  private String categoryNo;
  private String categoryName;
  private String categoryLrgName;
  private String categoryMidName;
  private String detailUrl;
  private LocalDateTime collectedAt;
}
