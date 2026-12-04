package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.global.client.G2bCallException;
import com.ssafy.bidalarm.global.client.G2bLimitClient;
import com.ssafy.bidalarm.global.client.G2bLimitPage;
import com.ssafy.bidalarm.global.client.G2bRetryPolicy;
import com.ssafy.bidalarm.global.client.RetryCounter;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** 한 구간의 지역·면허 제한을 999건씩 끝 페이지까지 받는다. FR-DATA-07.2 */
public class LimitListCollector {

  private static final int ROWS = 999;
  // 조달청 조회 기간 7일 미만 (2026-11-30 실측, BUG-172)
  private static final long WINDOW_DAYS = 6;
  private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmm");

  /** 지역·면허가 다른 것은 부르는 Client 메서드뿐이라 한 쪽 조회를 함수로 받는다. */
  @FunctionalInterface
  private interface PageFetcher {
    G2bLimitPage fetch(String inqryBgnDt, String inqryEndDt, int pageNo, int numOfRows);
  }

  private final G2bLimitClient client;
  private final G2bRetryPolicy retryPolicy;

  public LimitListCollector(G2bLimitClient client, G2bRetryPolicy retryPolicy) {
    this.client = client;
    this.retryPolicy = retryPolicy;
  }

  public CollectedLimits collect(String inqryBgnDt, String inqryEndDt, RetryCounter counter) {
    List<Map<String, String>> regions = new ArrayList<>();
    int regionCalls =
        collectAll("지역", client::fetchRegionPage, inqryBgnDt, inqryEndDt, counter, regions);
    List<Map<String, String>> licenses = new ArrayList<>();
    int licenseCalls =
        collectAll("면허", client::fetchLicensePage, inqryBgnDt, inqryEndDt, counter, licenses);
    return new CollectedLimits(regions, licenses, regionCalls + licenseCalls);
  }

  private int collectAll(
      String kind,
      PageFetcher fetcher,
      String inqryBgnDt,
      String inqryEndDt,
      RetryCounter counter,
      List<Map<String, String>> out) {
    LocalDateTime end = LocalDateTime.parse(inqryEndDt, FORMAT);
    LocalDateTime start = LocalDateTime.parse(inqryBgnDt, FORMAT);
    int calls = 0;
    do {
      LocalDateTime next = start.plusDays(WINDOW_DAYS);
      if (next.isAfter(end)) {
        next = end;
      }
      calls +=
          collectWindow(kind, fetcher, start.format(FORMAT), next.format(FORMAT), counter, out);
      start = next;
    } while (start.isBefore(end));
    return calls;
  }

  private int collectWindow(
      String kind,
      PageFetcher fetcher,
      String bgn,
      String end,
      RetryCounter counter,
      List<Map<String, String>> out) {
    G2bLimitPage first = fetch(fetcher, bgn, end, 1, counter);
    List<Map<String, String>> window = new ArrayList<>(first.items());
    int pages = Math.max(1, (first.totalCount() + ROWS - 1) / ROWS);
    for (int pageNo = 2; pageNo <= pages; pageNo++) {
      window.addAll(fetch(fetcher, bgn, end, pageNo, counter).items());
    }
    // 07.4가 공고 차수의 제한을 통째로 바꾸므로 일부만 받으면 있던 제한이 지워진다. 적게 받으면 실패로 둔다.
    if (window.size() < first.totalCount()) {
      throw new G2bCallException(
          String.format(
              "%s 제한을 덜 받았습니다 (%s~%s): 전체 %d건 중 %d건",
              kind, bgn, end, first.totalCount(), window.size()),
          null);
    }
    out.addAll(window);
    return pages;
  }

  private G2bLimitPage fetch(
      PageFetcher fetcher, String bgn, String end, int pageNo, RetryCounter counter) {
    return retryPolicy.call(() -> fetcher.fetch(bgn, end, pageNo, ROWS), counter);
  }
}
