package com.ssafy.bidalarm.match.domain;

import com.ssafy.bidalarm.prespec.domain.PreSpec;

/** 키워드별 맞음 글자가 붙은 맞춤 사전규격 한 행 (FR-MATCH-02.3). */
public class ScoredPreSpec extends PreSpec {
  private String matchFlags;

  public String getMatchFlags() {
    return matchFlags;
  }

  public void setMatchFlags(String matchFlags) {
    this.matchFlags = matchFlags;
  }
}
