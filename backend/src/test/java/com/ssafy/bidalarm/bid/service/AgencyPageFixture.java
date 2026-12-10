package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.global.client.G2bBidNotice;
import com.ssafy.bidalarm.global.client.G2bBidPage;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 샘플 공고 한 건을 본떠 공고번호·수요기관 코드·이름만 바꾼 가짜 응답 페이지를 만든다. */
final class AgencyPageFixture {

  private AgencyPageFixture() {}

  /** 공고 하나의 바뀐 칸. */
  record Item(String bidNo, String agencyCode, String agencyName) {}

  static G2bBidPage page(Item... items) {
    G2bBidNotice base = BidSampleFixture.samplePage().items().get(0);
    List<G2bBidNotice> list = new ArrayList<>();
    for (Item item : items) {
      Map<String, String> fields = new LinkedHashMap<>(base.fields());
      fields.put("bidNtceNo", item.bidNo());
      fields.put("bidNtceOrd", "000");
      fields.put("dminsttCd", item.agencyCode());
      fields.put("dminsttNm", item.agencyName());
      list.add(new G2bBidNotice(fields, "{}"));
    }
    return new G2bBidPage("00", list.size(), 1, 999, list);
  }
}
