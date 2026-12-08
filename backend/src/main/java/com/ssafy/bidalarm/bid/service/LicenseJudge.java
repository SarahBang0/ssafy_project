package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.domain.LicenseJudgement;
import com.ssafy.bidalarm.bid.domain.LicenseLimitRow;
import java.util.List;

/** 공고 면허 제한 x 회사 보유 면허 판정 (FR-BID-06.2). */
public class LicenseJudge {

  public LicenseJudgement judge(List<LicenseLimitRow> rows, List<String> companyLicenseCodes) {
    throw new UnsupportedOperationException("FR-BID-06.2 미구현");
  }
}
