package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.global.client.G2bBidClient;
import com.ssafy.bidalarm.global.client.G2bBidNotice;
import com.ssafy.bidalarm.global.client.G2bBidPage;
import com.ssafy.bidalarm.global.client.G2bRetryPolicy;
import com.ssafy.bidalarm.global.client.RetryCounter;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** 한 구간(inqryBgnDt~inqryEndDt)의 공고 목록을 999건씩 끝 페이지까지 받는다. */
public class BidListCollector {

  private static final int ROWS = 999;
  // 조달청 조회 기간 7일 미만 (2026-11-30 실측, BUG-172)
  private static final long WINDOW_DAYS = 6;
  private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmm");

  private final G2bBidClient client;
  private final G2bRetryPolicy retryPolicy;

  public BidListCollector(G2bBidClient client, G2bRetryPolicy retryPolicy) {
    this.client = client;
    this.retryPolicy = retryPolicy;
  }

  public CollectedBids collect(String inqryBgnDt, String inqryEndDt) {
    return collect(inqryBgnDt, inqryEndDt, new RetryCounter());
  }

  public CollectedBids collect(String inqryBgnDt, String inqryEndDt, RetryCounter counter) {
    LocalDateTime end = LocalDateTime.parse(inqryEndDt, FORMAT);
    LocalDateTime start = LocalDateTime.parse(inqryBgnDt, FORMAT);
    if (!start.plusDays(WINDOW_DAYS).isBefore(end)) {
      return collectWindow(inqryBgnDt, inqryEndDt, counter);
    }
    List<G2bBidNotice> items = new ArrayList<>();
    int callCount = 0;
    while (start.isBefore(end)) {
      LocalDateTime next = start.plusDays(WINDOW_DAYS);
      if (next.isAfter(end)) {
        next = end;
      }
      CollectedBids part = collectWindow(start.format(FORMAT), next.format(FORMAT), counter);
      items.addAll(part.items());
      callCount += part.callCount();
      start = next;
    }
    return new CollectedBids(items, callCount);
  }

  private CollectedBids collectWindow(String inqryBgnDt, String inqryEndDt, RetryCounter counter) {
    G2bBidPage first = fetch(inqryBgnDt, inqryEndDt, 1, counter);
    List<G2bBidNotice> items = new ArrayList<>(first.items());
    int pages = Math.max(1, (first.totalCount() + ROWS - 1) / ROWS);
    for (int pageNo = 2; pageNo <= pages; pageNo++) {
      items.addAll(fetch(inqryBgnDt, inqryEndDt, pageNo, counter).items());
    }
    return new CollectedBids(items, pages);
  }

  private G2bBidPage fetch(String inqryBgnDt, String inqryEndDt, int pageNo, RetryCounter counter) {
    return retryPolicy.call(() -> client.fetchPage(inqryBgnDt, inqryEndDt, pageNo, ROWS), counter);
  }
}
