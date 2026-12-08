package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.domain.LicenseGroup;
import com.ssafy.bidalarm.bid.domain.LicenseItem;
import com.ssafy.bidalarm.bid.domain.LicenseJudgement;
import com.ssafy.bidalarm.bid.domain.LicenseLimitRow;
import com.ssafy.bidalarm.bid.domain.QualificationReason;
import com.ssafy.bidalarm.bid.domain.QualificationStatus;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** 공고 면허 제한 x 회사 보유 면허 판정 (FR-BID-06.2). */
public class LicenseJudge {

  public LicenseJudgement judge(List<LicenseLimitRow> rows, List<String> companyLicenseCodes) {
    if (rows.isEmpty()) {
      return new LicenseJudgement(QualificationStatus.MET, List.of(), List.of());
    }
    Map<Integer, List<LicenseLimitRow>> byGroup = new TreeMap<>();
    rows.stream()
        .sorted(Comparator.comparingInt(LicenseLimitRow::limitNo))
        .forEach(r -> byGroup.computeIfAbsent(r.groupNo(), k -> new ArrayList<>()).add(r));

    List<LicenseGroup> groups = new ArrayList<>();
    byGroup.forEach(
        (no, list) ->
            groups.add(
                new LicenseGroup(
                    no, list.stream().map(r -> new LicenseItem(r.code(), r.name())).toList())));

    if (companyLicenseCodes.isEmpty()) {
      return new LicenseJudgement(
          QualificationStatus.UNKNOWN,
          groups,
          List.of(new QualificationReason("COMPANY_LICENSE_EMPTY", null, null, null, null, null)));
    }

    List<QualificationReason> unknownReasons = new ArrayList<>();
    List<QualificationReason> missingReasons = new ArrayList<>();
    for (Map.Entry<Integer, List<LicenseLimitRow>> e : byGroup.entrySet()) {
      boolean notMet = false;
      boolean unknown = false;
      List<String> required = new ArrayList<>();
      List<String> missing = new ArrayList<>();
      for (LicenseLimitRow r : e.getValue()) {
        if (r.code() != null) {
          required.add(r.code());
        }
        QualificationStatus s = judgeRow(r, companyLicenseCodes);
        if (s == QualificationStatus.NOT_MET) {
          notMet = true;
          missing.add(r.code());
        } else if (s == QualificationStatus.UNKNOWN) {
          unknown = true;
        }
      }
      if (notMet) {
        missingReasons.add(
            new QualificationReason("LICENSE_MISSING", e.getKey(), required, missing, null, null));
      } else if (unknown) {
        unknownReasons.add(
            new QualificationReason("LICENSE_CODE_EMPTY", e.getKey(), null, null, null, null));
      } else {
        return new LicenseJudgement(QualificationStatus.MET, groups, List.of());
      }
    }
    if (!unknownReasons.isEmpty()) {
      return new LicenseJudgement(QualificationStatus.UNKNOWN, groups, unknownReasons);
    }
    return new LicenseJudgement(QualificationStatus.NOT_MET, groups, missingReasons);
  }

  private static QualificationStatus judgeRow(LicenseLimitRow row, List<String> held) {
    if (row.code() != null && held.contains(row.code())) {
      return QualificationStatus.MET;
    }
    for (String code : permittedCodes(row.permittedIndustries())) {
      if (held.contains(code)) {
        return QualificationStatus.MET;
      }
    }
    return row.code() == null ? QualificationStatus.UNKNOWN : QualificationStatus.NOT_MET;
  }

  /** `[이름/코드], [이름/코드]` 전체가 맞을 때만 코드 목록. 하나라도 깨지면 빈 목록. */
  private static List<String> permittedCodes(String text) {
    if (text == null) {
      return List.of();
    }
    String t = text.trim();
    if (t.length() < 2 || !t.startsWith("[") || !t.endsWith("]")) {
      return List.of();
    }
    List<String> codes = new ArrayList<>();
    for (String item : t.substring(1, t.length() - 1).split("\\]\\s*,\\s*\\[", -1)) {
      int slash = item.lastIndexOf('/');
      if (slash < 1) {
        return List.of();
      }
      String code = item.substring(slash + 1);
      if (!code.matches("\\d+")) {
        return List.of();
      }
      codes.add(code);
    }
    return codes;
  }
}
