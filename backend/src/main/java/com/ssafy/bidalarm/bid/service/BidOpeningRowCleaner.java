package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.domain.BidOpeningRow;
import com.ssafy.bidalarm.global.client.G2bOpeningRow;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** 조달청 개찰 줄을 정리한다. */
public class BidOpeningRowCleaner {

  public List<BidOpeningRow> clean(List<G2bOpeningRow> rows) {
    long maxOrd = rows.stream().mapToLong(r -> toNumber(r.bidOrd())).max().orElse(0);
    List<G2bOpeningRow> latestOrd =
        rows.stream().filter(r -> toNumber(r.bidOrd()) == maxOrd).toList();
    long maxRebid = latestOrd.stream().mapToLong(r -> toNumber(r.rebidNo())).max().orElse(0);
    return latestOrd.stream()
        .filter(r -> toNumber(r.rebidNo()) == maxRebid)
        .map(this::toRow)
        .sorted(
            Comparator.comparing(
                BidOpeningRow::rank, Comparator.nullsLast(Comparator.<Integer>naturalOrder())))
        .toList();
  }

  public Optional<BidOpeningRow> firstPlace(List<BidOpeningRow> cleaned) {
    return cleaned.stream().filter(r -> r.rank() != null && r.rank() == 1).findFirst();
  }

  private BidOpeningRow toRow(G2bOpeningRow r) {
    Long rank = toLong(r.rank());
    Integer rankInt =
        rank != null && rank >= 1 && rank <= Integer.MAX_VALUE ? rank.intValue() : null;
    return new BidOpeningRow(
        rankInt,
        r.companyName(),
        toBusinessNo(r.businessNo()),
        toLong(r.bidAmount()),
        toDecimal(r.bidRate()),
        r.remark() == null || r.remark().isEmpty() ? null : r.remark());
  }

  private long toNumber(String s) {
    Long v = toLong(s);
    return v == null ? 0 : v;
  }

  private Long toLong(String s) {
    if (s == null || !s.matches("\\d+")) {
      return null;
    }
    try {
      return Long.parseLong(s);
    } catch (NumberFormatException e) {
      return null;
    }
  }

  private String toBusinessNo(String s) {
    if (s == null) {
      return null;
    }
    String digits = s.replace("-", "");
    return digits.matches("\\d{10}") ? digits : null;
  }

  private BigDecimal toDecimal(String s) {
    if (s == null) {
      return null;
    }
    try {
      return new BigDecimal(s);
    } catch (NumberFormatException e) {
      return null;
    }
  }
}
