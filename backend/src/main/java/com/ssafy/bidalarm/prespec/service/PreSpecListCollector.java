package com.ssafy.bidalarm.prespec.service;

import com.ssafy.bidalarm.global.client.G2bPreSpec;
import com.ssafy.bidalarm.global.client.G2bPreSpecClient;
import com.ssafy.bidalarm.global.client.G2bPreSpecPage;
import java.util.ArrayList;
import java.util.List;

/** 한 구간(inqryBgnDt~inqryEndDt)의 사전규격 목록을 999건씩 끝 페이지까지 받는다. */
public class PreSpecListCollector {

  private static final int ROWS = 999;

  private final G2bPreSpecClient client;

  public PreSpecListCollector(G2bPreSpecClient client) {
    this.client = client;
  }

  public CollectedPreSpecs collect(String inqryBgnDt, String inqryEndDt) {
    G2bPreSpecPage first = client.fetchPage(inqryBgnDt, inqryEndDt, 1, ROWS);
    List<G2bPreSpec> items = new ArrayList<>(first.items());
    int pages = Math.max(1, (first.totalCount() + ROWS - 1) / ROWS);
    for (int pageNo = 2; pageNo <= pages; pageNo++) {
      items.addAll(client.fetchPage(inqryBgnDt, inqryEndDt, pageNo, ROWS).items());
    }
    return new CollectedPreSpecs(items, pages);
  }
}
