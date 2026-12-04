package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.domain.BidChange;
import com.ssafy.bidalarm.bid.domain.BidChangeSource;
import com.ssafy.bidalarm.bid.domain.BidChangeType;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** 앞뒤 두 차수를 비교해 달라진 항목만 돌려준다 (FR-DATA-06.1). */
public class BidChangeCalculator {

  public List<BidChange> calculate(BidChangeSource before, BidChangeSource after) {
    List<BidChange> changes = new ArrayList<>();

    boolean sameCloseAndOpen =
        Objects.equals(before.closeAt(), before.openAt())
            && Objects.equals(after.closeAt(), after.openAt());
    if (!sameCloseAndOpen) {
      add(changes, BidChangeType.CLOSE_AT, text(before.closeAt()), text(after.closeAt()));
    }
    add(changes, BidChangeType.OPEN_AT, text(before.openAt()), text(after.openAt()));
    add(
        changes,
        BidChangeType.ESTIMATED_PRICE,
        text(before.estimatedPrice()),
        text(after.estimatedPrice()));
    add(
        changes,
        BidChangeType.BUDGET_AMOUNT,
        text(before.budgetAmount()),
        text(after.budgetAmount()));
    add(changes, BidChangeType.TITLE, before.title(), after.title());

    Set<String> beforeNames = names(before.attachmentNames());
    Set<String> afterNames = names(after.attachmentNames());
    for (String name : beforeNames) {
      if (!afterNames.contains(name)) {
        changes.add(new BidChange(BidChangeType.ATTACHMENT_REMOVED, name, null));
      }
    }
    for (String name : afterNames) {
      if (!beforeNames.contains(name)) {
        changes.add(new BidChange(BidChangeType.ATTACHMENT_ADDED, null, name));
      }
    }
    return changes;
  }

  private static void add(
      List<BidChange> changes, BidChangeType type, String oldValue, String newValue) {
    if (!Objects.equals(oldValue, newValue)) {
      changes.add(new BidChange(type, oldValue, newValue));
    }
  }

  private static String text(LocalDateTime value) {
    return value == null ? null : value.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
  }

  private static String text(Long value) {
    return value == null ? null : value.toString();
  }

  private static Set<String> names(List<String> raw) {
    Set<String> result = new LinkedHashSet<>();
    for (String name : raw) {
      if (name != null && !name.isBlank()) {
        result.add(name.strip());
      }
    }
    return result;
  }
}
