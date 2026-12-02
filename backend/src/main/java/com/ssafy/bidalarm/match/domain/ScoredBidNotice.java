package com.ssafy.bidalarm.match.domain;

import com.ssafy.bidalarm.bid.domain.BidNotice;

/** 맞춤 점수가 붙은 공고 한 행 (FR-MATCH-01.3). */
public class ScoredBidNotice extends BidNotice {
  private int score;

  public int getScore() {
    return score;
  }

  public void setScore(int score) {
    this.score = score;
  }
}
