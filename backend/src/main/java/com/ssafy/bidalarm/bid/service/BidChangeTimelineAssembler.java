package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.domain.BidChange;
import com.ssafy.bidalarm.bid.domain.BidChangeRow;
import com.ssafy.bidalarm.bid.domain.BidChangeStep;
import com.ssafy.bidalarm.bid.domain.BidOrdRow;
import com.ssafy.bidalarm.bid.domain.BidStatus;
import java.util.Comparator;
import java.util.List;

/** 차수 목록과 변경 행을 차수 묶음 타임라인으로 만든다 (FR-BID-05.1). */
public class BidChangeTimelineAssembler {

  public List<BidChangeStep> assemble(List<BidChangeRow> rows, List<BidOrdRow> ords) {
    List<BidOrdRow> active =
        ords.stream()
            .filter(o -> o.status() != BidStatus.CANCELED)
            .sorted(Comparator.comparing(BidOrdRow::bidOrd))
            .toList();
    return java.util.stream.IntStream.range(1, active.size())
        .mapToObj(
            i -> {
              BidOrdRow cur = active.get(i);
              List<BidChange> changes =
                  rows.stream()
                      .filter(r -> r.bidOrd().equals(cur.bidOrd()))
                      .map(r -> new BidChange(r.type(), r.oldValue(), r.newValue()))
                      .toList();
              return new BidChangeStep(
                  cur.bidOrd(), active.get(i - 1).bidOrd(), cur.registeredAt(), changes);
            })
        .toList();
  }
}
