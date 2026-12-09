package com.ssafy.bidalarm.board.service;

import com.ssafy.bidalarm.bid.service.BidNoticeFinder;
import org.springframework.stereotype.Component;

/** 글에 붙일 공고 번호 정리. 글 쓰기·고치기가 같이 쓴다. FR-BOARD-03.1·03.3 */
@Component
public class PostBidTagResolver {

  private final BidNoticeFinder bidNoticeFinder;

  public PostBidTagResolver(BidNoticeFinder bidNoticeFinder) {
    this.bidNoticeFinder = bidNoticeFinder;
  }

  /**
   * bidNo가 null이면 null, 있으면 공고를 찾아 번호를 돌려준다(없으면 BID_NOT_FOUND). 형식 검사(빈 값·20자 초과 → INVALID_INPUT)와
   * 정리(공백·대문자)는 BidNoticeFinder 안에 있다.
   */
  public String resolve(String bidNo) {
    return bidNo == null ? null : bidNoticeFinder.find(bidNo).getBidNo();
  }
}
