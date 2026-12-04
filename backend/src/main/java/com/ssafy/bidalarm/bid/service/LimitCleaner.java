package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.domain.CleanedLicenseLimit;
import com.ssafy.bidalarm.bid.domain.CleanedLimits;
import com.ssafy.bidalarm.bid.domain.CleanedRegionLimit;
import com.ssafy.bidalarm.global.parse.G2bValues;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** 받은 지역·면허 제한을 용역만 골라 저장 칸 값으로 조립한다 (FR-DATA-07.3). */
public class LimitCleaner {

  private static final String SERVICE = "용역";
  private static final Pattern CODE = Pattern.compile("[0-9]{4}");

  public LimitCleaner() {}

  public CleanedLimits clean(CollectedLimits collected) {
    List<CleanedRegionLimit> regions =
        collected.regions().stream().filter(LimitCleaner::isService).map(this::region).toList();
    List<CleanedLicenseLimit> licenses =
        collected.licenses().stream().filter(LimitCleaner::isService).map(this::license).toList();
    return new CleanedLimits(regions, licenses);
  }

  private static boolean isService(Map<String, String> row) {
    return SERVICE.equals(G2bValues.text(row.get("bsnsDivNm")));
  }

  private CleanedRegionLimit region(Map<String, String> f) {
    return new CleanedRegionLimit(
        G2bValues.text(f.get("bidNtceNo")),
        G2bValues.text(f.get("bidNtceOrd")),
        intValue(f.get("lmtSno")),
        G2bValues.text(f.get("prtcptPsblRgnNm")),
        G2bValues.dateTime(f.get("rgstDt")));
  }

  private CleanedLicenseLimit license(Map<String, String> f) {
    String raw = G2bValues.text(f.get("lcnsLmtNm"));
    String code = null;
    String name = raw;
    if (raw != null) {
      int slash = raw.lastIndexOf('/');
      if (slash >= 0) {
        String tail = raw.substring(slash + 1).strip();
        if (CODE.matcher(tail).matches()) {
          code = tail;
          name = G2bValues.text(raw.substring(0, slash));
        }
      }
      // 코드가 4자리가 아니어도 이름을 통째로 남긴다: 제한이 있다는 사실이 사라지면 지원할 수 없는 공고를 가능으로 알릴 수 있다.
    }
    return new CleanedLicenseLimit(
        G2bValues.text(f.get("bidNtceNo")),
        G2bValues.text(f.get("bidNtceOrd")),
        intValue(f.get("lmtGrpNo")),
        intValue(f.get("lmtSno")),
        code,
        name,
        G2bValues.text(f.get("permsnIndstrytyList")),
        G2bValues.dateTime(f.get("rgstDt")));
  }

  private static Integer intValue(String raw) {
    Long value = G2bValues.amount(raw);
    return value == null || value > Integer.MAX_VALUE ? null : value.intValue();
  }
}
