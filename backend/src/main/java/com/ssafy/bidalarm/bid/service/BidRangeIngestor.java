package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.agency.service.AgencySaver;
import com.ssafy.bidalarm.bid.domain.CleanedBidNotice;
import com.ssafy.bidalarm.bid.mapper.BidNoticeMapper;
import com.ssafy.bidalarm.global.collect.CollectTally;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * 구간 하나 받기 → 정제 → 저장 → 기관 저장(FR-REVIEW-01.1, 실패해도 계속) → 취소 반영 → 변경 계산 (FR-DATA-01.5, 06.4). 트랜잭션은
 * 저장(Saver)만 건다.
 */
@Service
public class BidRangeIngestor {

  private static final Logger log = LoggerFactory.getLogger(BidRangeIngestor.class);

  private final BidListCollector collector;
  private final BidNoticeCleaner cleaner;
  private final BidNoticeSaver saver;
  private final BidNoticeMapper noticeMapper;
  private final BidChangeBatch changeBatch;
  private final AgencySaver agencySaver;

  public BidRangeIngestor(
      BidListCollector collector,
      BidNoticeCleaner cleaner,
      BidNoticeSaver saver,
      BidNoticeMapper noticeMapper,
      BidChangeBatch changeBatch,
      AgencySaver agencySaver) {
    this.collector = collector;
    this.cleaner = cleaner;
    this.saver = saver;
    this.noticeMapper = noticeMapper;
    this.changeBatch = changeBatch;
    this.agencySaver = agencySaver;
  }

  public IngestResult ingest(CollectRange range) {
    return ingest(range, new CollectTally());
  }

  /** 정기 회차용: 재시도·건수를 누적기에 쌓는다. 건수는 저장 직후, 취소 반영 전에 쌓는다. */
  public IngestResult ingest(CollectRange range, CollectTally tally) {
    CollectedBids collected =
        collector.collect(range.startParam(), range.endParam(), tally.retryCounter());
    List<CleanedBidNotice> cleaned = collected.items().stream().map(cleaner::clean).toList();
    SaveResult saveResult = saver.save(cleaned);
    tally.add(saveResult.inserted(), saveResult.updated(), saveResult.skipped());
    try {
      agencySaver.saveNew(cleaned);
    } catch (RuntimeException e) {
      log.error("기관 저장 실패 (공고 저장은 끝남)", e);
    }
    noticeMapper.markCanceledNotices();
    changeBatch.updateAll(
        cleaned.stream()
            .filter(CleanedBidNotice::hasRequired)
            .map(CleanedBidNotice::bidNo)
            .collect(Collectors.toCollection(LinkedHashSet::new)));
    return new IngestResult(
        collected.callCount(),
        saveResult.saved(),
        saveResult.skipped(),
        saveResult.inserted(),
        saveResult.updated());
  }
}
