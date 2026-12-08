package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.domain.QualificationReason;
import com.ssafy.bidalarm.bid.domain.QualificationStatus;
import com.ssafy.bidalarm.bid.domain.RegionJudgement;
import java.util.ArrayList;
import java.util.List;

/** 공고 지역 제한 x 회사 소재 지역 판정 (FR-BID-06.1). */
public class RegionJudge {

  public RegionJudgement judge(List<String> limitNames, String companyRegion) {
    if (limitNames.isEmpty()) {
      return new RegionJudgement(QualificationStatus.MET, List.of(), List.of());
    }
    List<String> limits = new ArrayList<>();
    boolean nameEmpty = false;
    for (String name : limitNames) {
      if (name == null || name.isBlank()) {
        nameEmpty = true;
      } else {
        limits.add(name);
      }
    }
    if (companyRegion == null || companyRegion.isBlank()) {
      return unknown(limits, List.of(reason("COMPANY_REGION_EMPTY", null, null)));
    }

    String[] company = split(companyRegion);
    boolean met = false;
    List<String> detailLimits = new ArrayList<>();
    for (String limit : limits) {
      QualificationStatus s = judgeRow(split(limit), company);
      if (s == QualificationStatus.MET) {
        met = true;
      } else if (s == QualificationStatus.UNKNOWN) {
        detailLimits.add(limit);
      }
    }
    if (met) {
      return new RegionJudgement(QualificationStatus.MET, limits, List.of());
    }
    List<QualificationReason> reasons = new ArrayList<>();
    if (!detailLimits.isEmpty()) {
      reasons.add(reason("REGION_DETAIL_UNKNOWN", detailLimits, companyRegion));
    }
    if (nameEmpty) {
      reasons.add(reason("REGION_NAME_EMPTY", null, null));
    }
    if (!reasons.isEmpty()) {
      return unknown(limits, reasons);
    }
    return new RegionJudgement(
        QualificationStatus.NOT_MET,
        limits,
        List.of(reason("REGION_MISMATCH", limits, companyRegion)));
  }

  private static QualificationStatus judgeRow(String[] limit, String[] company) {
    if (!limit[0].equals(company[0])) {
      return QualificationStatus.NOT_MET;
    }
    if (limit.length == 1) {
      return QualificationStatus.MET;
    }
    if (company.length == 1) {
      return QualificationStatus.UNKNOWN;
    }
    if (!limit[1].equals(company[1])) {
      return QualificationStatus.NOT_MET;
    }
    return limit.length == 2 ? QualificationStatus.MET : QualificationStatus.UNKNOWN;
  }

  private static String[] split(String s) {
    return s.trim().split("\\s+");
  }

  private static RegionJudgement unknown(List<String> limits, List<QualificationReason> reasons) {
    return new RegionJudgement(QualificationStatus.UNKNOWN, limits, reasons);
  }

  private static QualificationReason reason(String code, List<String> limits, String company) {
    return new QualificationReason(code, null, null, null, limits, company);
  }
}
