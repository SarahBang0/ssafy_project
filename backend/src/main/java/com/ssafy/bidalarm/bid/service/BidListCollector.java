package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.global.client.G2bBidClient;
import com.ssafy.bidalarm.global.client.G2bBidNotice;
import com.ssafy.bidalarm.global.client.G2bBidPage;
import java.util.ArrayList;
import java.util.List;

/** 한 구간(inqryBgnDt~inqryEndDt)의 공고 목록을 999건씩 끝 페이지까지 받는다. */
public class BidListCollector {

  private static final int ROWS = 999;

  private final G2bBidClient client;

  public BidListCollector(G2bBidClient client) {
    this.client = client;
  }

  public CollectedBids collect(String inqryBgnDt, String inqryEndDt) {
    G2bBidPage first = client.fetchPage(inqryBgnDt, inqryEndDt, 1, ROWS);
    List<G2bBidNotice> items = new ArrayList<>(first.items());
    int pages = Math.max(1, (first.totalCount() + ROWS - 1) / ROWS);
    for (int pageNo = 2; pageNo <= pages; pageNo++) {
      items.addAll(client.fetchPage(inqryBgnDt, inqryEndDt, pageNo, ROWS).items());
    }
    return new CollectedBids(items, pages);
  }
}
