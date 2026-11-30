package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.domain.CleanedBidNotice;
import com.ssafy.bidalarm.global.client.G2bBidNotice;
import com.ssafy.bidalarm.global.parse.G2bValues;
import java.time.LocalDateTime;
import java.util.Map;

/** 공고 한 건을 bid_notice 칼럼 값으로 조립한다 (FR-DATA-04.2). */
public class BidNoticeCleaner {

  public CleanedBidNotice clean(G2bBidNotice notice) {
    Map<String, String> f = notice.fields();
    LocalDateTime openAt = G2bValues.dateTime(f.get("opengDt"));
    LocalDateTime closeAt = G2bValues.dateTime(f.get("bidClseDt"));
    return new CleanedBidNotice(
        G2bValues.text(f.get("bidNtceNo")),
        G2bValues.text(f.get("bidNtceOrd")),
        G2bValues.text(f.get("ntceKindNm")),
        renotice(f.get("reNtceYn")),
        G2bValues.text(f.get("befBidBbancNo")),
        G2bValues.text(f.get("bidNtceNm")),
        G2bValues.text(f.get("dminsttCd")),
        G2bValues.text(f.get("dminsttNm")),
        G2bValues.text(f.get("ntceInsttCd")),
        G2bValues.text(f.get("ntceInsttNm")),
        G2bValues.amount(f.get("presmptPrce")),
        G2bValues.amount(f.get("asignBdgtAmt")),
        G2bValues.dateTime(f.get("bidNtceDt")),
        closeAt != null ? closeAt : openAt,
        openAt,
        G2bValues.dateTime(f.get("rgstDt")),
        G2bValues.text(f.get("cntrctCnclsMthdNm")),
        G2bValues.text(f.get("sucsfbidMthdCd")),
        G2bValues.text(f.get("sucsfbidMthdNm")),
        G2bValues.text(f.get("pubPrcrmntClsfcNo")),
        G2bValues.text(f.get("pubPrcrmntClsfcNm")),
        G2bValues.text(f.get("pubPrcrmntLrgClsfcNm")),
        G2bValues.text(f.get("pubPrcrmntMidClsfcNm")),
        G2bValues.text(f.get("bidNtceDtlUrl")),
        notice.rawJson());
  }

  private static Boolean renotice(String raw) {
    String text = G2bValues.text(raw);
    if ("Y".equals(text)) {
      return true;
    }
    if ("N".equals(text)) {
      return false;
    }
    return null;
  }
}
