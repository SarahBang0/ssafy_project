package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.domain.BidLimits;
import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.domain.BidSummaryInput;
import com.ssafy.bidalarm.bid.domain.BidSummaryInputStatus;
import com.ssafy.bidalarm.bid.domain.LicenseLimitRow;
import com.ssafy.bidalarm.bid.domain.LimitState;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** 공고·제한 정보로 AI 요약 입력을 만든다. FR-AI-02.2 */
@Component
public class BidSummaryInputBuilder {

  private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

  public BidSummaryInput build(BidNotice notice, BidLimits limits) {
    if (limits.regionState() == LimitState.NOT_COLLECTED
        || limits.licenseState() == LimitState.NOT_COLLECTED) {
      return new BidSummaryInput(BidSummaryInputStatus.NOT_YET, null, null, null, null, null, null);
    }

    String amount = null;
    String amountText = null;
    Long estimated = notice.getEstimatedPrice();
    Long budget = notice.getBudgetAmount();
    if (estimated != null && estimated > 0) {
      amountText = String.format(Locale.ROOT, "%,d원", estimated);
      amount = "추정가격 " + amountText;
    } else if (budget != null && budget > 0) {
      amountText = String.format(Locale.ROOT, "%,d원", budget);
      amount = "배정예산 " + amountText;
    }

    String evaluation = blankToNull(notice.getAwardMethodName());
    if (evaluation == null) {
      evaluation = blankToNull(notice.getContractMethod());
    }

    LocalDateTime close = notice.getCloseAt() != null ? notice.getCloseAt() : notice.getOpenAt();
    List<String> parts = new ArrayList<>();
    if (notice.getNoticedAt() != null) {
      parts.add("공고 " + notice.getNoticedAt().format(FORMAT));
    }
    if (close != null) {
      parts.add("마감 " + close.format(FORMAT));
    }
    if (notice.getOpenAt() != null) {
      parts.add("개찰 " + notice.getOpenAt().format(FORMAT));
    }
    String schedule = parts.isEmpty() ? null : String.join(" / ", parts);
    String closeText = close == null ? null : close.format(FORMAT);

    if (amount == null && evaluation == null && schedule == null) {
      return new BidSummaryInput(
          BidSummaryInputStatus.NOT_TARGET, null, null, null, null, null, null);
    }
    return new BidSummaryInput(
        BidSummaryInputStatus.READY,
        qualification(limits),
        amount,
        amountText,
        evaluation,
        schedule,
        closeText);
  }

  private static String qualification(BidLimits limits) {
    String region =
        limits.regionState() == LimitState.LIMITED
            ? "지역 제한: " + String.join("·", limits.regionNames())
            : "지역 제한 없음";
    String license = "면허 제한 없음";
    if (limits.licenseState() == LimitState.LIMITED) {
      Map<Integer, List<LicenseLimitRow>> groups = new TreeMap<>();
      for (LicenseLimitRow row : limits.licenseRows()) {
        groups.computeIfAbsent(row.groupNo(), k -> new ArrayList<>()).add(row);
      }
      license =
          "면허 제한: "
              + groups.values().stream()
                  .map(
                      rows ->
                          rows.stream()
                              .sorted(Comparator.comparingInt(LicenseLimitRow::limitNo))
                              .map(LicenseLimitRow::name)
                              .collect(Collectors.joining(" + ", "[", "]")))
                  .collect(Collectors.joining(" 또는 "));
    }
    return region + " / " + license;
  }

  private static String blankToNull(String s) {
    return s == null || s.isBlank() ? null : s.strip();
  }
}
