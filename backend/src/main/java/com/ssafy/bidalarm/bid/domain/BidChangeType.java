package com.ssafy.bidalarm.bid.domain;

/** 두 차수 사이에서 달라진 항목의 종류 (FR-DATA-06). 선언 순서가 결과 순서다. */
public enum BidChangeType {
  CLOSE_AT,
  OPEN_AT,
  ESTIMATED_PRICE,
  BUDGET_AMOUNT,
  TITLE,
  ATTACHMENT_REMOVED,
  ATTACHMENT_ADDED
}
