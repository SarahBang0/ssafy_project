package com.ssafy.bidalarm.prespec.service;

import com.ssafy.bidalarm.global.client.G2bPreSpec;
import com.ssafy.bidalarm.global.client.G2bPreSpecClient;
import com.ssafy.bidalarm.global.client.G2bPreSpecPage;
import com.ssafy.bidalarm.global.client.G2bRetryPolicy;
import com.ssafy.bidalarm.global.client.RetryCounter;
import java.util.ArrayList;
import java.util.List;

/** 한 구간(inqryBgnDt~inqryEndDt)의 사전규격 목록을 999건씩 끝 페이지까지 받는다. */
public class PreSpecListCollector {

  private static final int ROWS = 999;

  private final G2bPreSpecClient client;

  private final G2bRetryPolicy retryPolicy;

  public PreSpecListCollector(G2bPreSpecClient client, G2bRetryPolicy retryPolicy) {
    this.client = client;
    this.retryPolicy = retryPolicy;
  }

  public CollectedPreSpecs collect(String inqryBgnDt, String inqryEndDt) {
    return collect(inqryBgnDt, inqryEndDt, new RetryCounter());
  }

  public CollectedPreSpecs collect(String inqryBgnDt, String inqryEndDt, RetryCounter counter) {
    G2bPreSpecPage first = fetch(inqryBgnDt, inqryEndDt, 1, counter);
    List<G2bPreSpec> items = new ArrayList<>(first.items());
    int pages = Math.max(1, (first.totalCount() + ROWS - 1) / ROWS);
    for (int pageNo = 2; pageNo <= pages; pageNo++) {
      items.addAll(fetch(inqryBgnDt, inqryEndDt, pageNo, counter).items());
    }
    return new CollectedPreSpecs(items, pages);
  }

  private G2bPreSpecPage fetch(
      String inqryBgnDt, String inqryEndDt, int pageNo, RetryCounter counter) {
    return retryPolicy.call(() -> client.fetchPage(inqryBgnDt, inqryEndDt, pageNo, ROWS), counter);
  }
}
