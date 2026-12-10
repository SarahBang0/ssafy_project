package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.domain.BidChange;
import com.ssafy.bidalarm.bid.domain.BidChangeNoteInput;
import com.ssafy.bidalarm.bid.domain.BidChangeStep;
import com.ssafy.bidalarm.bid.domain.BidChangeType;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** 변경 단계로 AI 해설 입력을 만든다. FR-AI-06.2 */
@Component
public class BidChangeNoteInputBuilder {

  private static final DateTimeFormatter DATE_TIME =
      DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
  private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
  private static final DateTimeFormatter HOUR_MINUTE = DateTimeFormatter.ofPattern("HH:mm");
  private static final DateTimeFormatter HOUR_MINUTE_SECOND =
      DateTimeFormatter.ofPattern("HH:mm:ss");

  public Optional<BidChangeNoteInput> build(BidChangeStep step) {
    List<BidChange> changes = step.changes();
    if (changes == null || changes.isEmpty()) {
      return Optional.empty();
    }
    List<BidChange> sorted = new ArrayList<>(changes);
    sorted.sort(Comparator.comparing(BidChange::type));

    List<String> facts = new ArrayList<>();
    List<String> addedFiles = new ArrayList<>();
    int removed = 0;
    int added = 0;
    int attachmentIndex = -1;
    for (BidChange change : sorted) {
      switch (change.type()) {
        case CLOSE_AT -> facts.add(timeFact("입찰 마감", change));
        case OPEN_AT -> facts.add(timeFact("개찰", change));
        case ESTIMATED_PRICE -> facts.add(amountFact("추정가격", change));
        case BUDGET_AMOUNT -> facts.add(amountFact("배정예산", change));
        case TITLE -> facts.add("공고명이 바뀜");
        case ATTACHMENT_REMOVED, ATTACHMENT_ADDED -> {
          if (attachmentIndex < 0) {
            attachmentIndex = facts.size();
            facts.add("");
          }
          if (change.type() == BidChangeType.ATTACHMENT_REMOVED) {
            removed++;
          } else {
            added++;
            addedFiles.add(change.newValue());
          }
        }
      }
    }
    if (attachmentIndex >= 0) {
      List<String> parts = new ArrayList<>();
      if (removed > 0) {
        parts.add(removed + "개 빠" + (added > 0 ? "지고" : "짐"));
      }
      if (added > 0) {
        parts.add(added + "개 추가됨");
      }
      facts.set(attachmentIndex, "첨부 " + String.join(" ", parts));
    }
    return Optional.of(new BidChangeNoteInput(List.copyOf(facts), List.copyOf(addedFiles)));
  }

  private static String timeFact(String label, BidChange change) {
    if (change.oldValue() == null) {
      return label + "이 새로 정해짐: " + format(parse(change.newValue()));
    }
    if (change.newValue() == null) {
      return label + "이 없어짐 (전: " + format(parse(change.oldValue())) + ")";
    }
    LocalDateTime before = parse(change.oldValue());
    LocalDateTime after = parse(change.newValue());
    long days = ChronoUnit.DAYS.between(before.toLocalDate(), after.toLocalDate());
    if (days == 0) {
      boolean sameMinute =
          before.truncatedTo(ChronoUnit.MINUTES).equals(after.truncatedTo(ChronoUnit.MINUTES));
      DateTimeFormatter f = sameMinute ? HOUR_MINUTE_SECOND : HOUR_MINUTE;
      return label
          + " 시각이 바뀜 "
          + before.format(f)
          + " → "
          + after.format(f)
          + " ("
          + after.format(DATE)
          + ")";
    }
    return label
        + "이 "
        + Math.abs(days)
        + "일 "
        + (days > 0 ? "늦어짐" : "앞당겨짐")
        + ": "
        + format(before)
        + " → "
        + format(after);
  }

  private static String amountFact(String label, BidChange change) {
    if (change.newValue() == null) {
      return label + " 기재가 없어짐 (전: " + won(change.oldValue()) + ")";
    }
    if (change.oldValue() == null || Long.parseLong(change.oldValue()) == 0) {
      return label + "이 새로 기재됨: " + won(change.newValue());
    }
    long before = Long.parseLong(change.oldValue());
    long after = Long.parseLong(change.newValue());
    long diff = Math.abs(after - before);
    long percent =
        BigDecimal.valueOf(diff)
            .multiply(BigDecimal.valueOf(100))
            .divide(BigDecimal.valueOf(Math.abs(before)), 0, RoundingMode.HALF_UP)
            .longValue();
    return label
        + " "
        + won(Long.toString(diff))
        + (percent > 0 ? "(" + percent + "%)" : "")
        + (after > before ? " 늘어남" : " 줄어듦")
        + ": "
        + won(change.oldValue())
        + " → "
        + won(change.newValue());
  }

  private static String won(String value) {
    return String.format(Locale.ROOT, "%,d원", Long.parseLong(value));
  }

  private static LocalDateTime parse(String value) {
    return LocalDateTime.parse(value);
  }

  private static String format(LocalDateTime value) {
    return value.format(DATE_TIME);
  }
}
