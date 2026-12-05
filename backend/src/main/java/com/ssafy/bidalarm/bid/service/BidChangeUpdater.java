package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.domain.BidChange;
import com.ssafy.bidalarm.bid.domain.BidChangeNotice;
import com.ssafy.bidalarm.bid.domain.BidChangeRow;
import com.ssafy.bidalarm.bid.domain.BidChangeSource;
import com.ssafy.bidalarm.bid.mapper.BidChangeMapper;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/** 공고 하나의 변경 목록을 계산해 저장한다 (FR-DATA-06.3). */
@Service
public class BidChangeUpdater {

  private final BidChangeMapper mapper;
  private final BidChangeAttachmentNames attachmentNames;
  private final BidChangeCalculator calculator;
  private final BidChangeSaver saver;
  private final TransactionTemplate transactionTemplate;

  public BidChangeUpdater(
      BidChangeMapper mapper,
      BidChangeAttachmentNames attachmentNames,
      BidChangeCalculator calculator,
      BidChangeSaver saver,
      TransactionTemplate transactionTemplate) {
    this.mapper = mapper;
    this.attachmentNames = attachmentNames;
    this.calculator = calculator;
    this.saver = saver;
    this.transactionTemplate = transactionTemplate;
  }

  public void update(String bidNo) {
    // 트랜잭션 밖에서 센다: MySQL REPEATABLE READ에서는 트랜잭션 안에서 먼저 읽으면
    // 스냅샷이 잠금 전으로 정해져, 잠금 뒤에도 옛 차수를 보게 된다.
    if (mapper.countOrds(bidNo) < 2) {
      return;
    }
    transactionTemplate.executeWithoutResult(
        status -> {
          mapper.lockBid(bidNo);
          List<BidChangeNotice> notices = mapper.findActiveNotices(bidNo);
          List<BidChangeRow> rows = new ArrayList<>();
          for (int i = 1; i < notices.size(); i++) {
            BidChangeNotice before = notices.get(i - 1);
            BidChangeNotice after = notices.get(i);
            for (BidChange change : calculator.calculate(source(before), source(after))) {
              rows.add(
                  new BidChangeRow(
                      after.bidOrd(),
                      before.bidOrd(),
                      change.type(),
                      change.oldValue(),
                      change.newValue(),
                      after.registeredAt()));
            }
          }
          saver.save(bidNo, rows);
        });
  }

  private BidChangeSource source(BidChangeNotice notice) {
    return new BidChangeSource(
        notice.closeAt(),
        notice.openAt(),
        notice.estimatedPrice(),
        notice.budgetAmount(),
        notice.title(),
        attachmentNames.read(notice.rawJson()));
  }
}
