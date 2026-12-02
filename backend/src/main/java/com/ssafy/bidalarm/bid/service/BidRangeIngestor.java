package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.domain.CleanedBidNotice;
import com.ssafy.bidalarm.bid.mapper.BidNoticeMapper;
import com.ssafy.bidalarm.global.collect.CollectTally;
import java.util.List;
import org.springframework.stereotype.Service;

/** 구간 하나 받기 → 정제 → 저장 → 취소 반영 (FR-DATA-01.5). 트랜잭션은 저장(Saver)만 건다. */
@Service
public class BidRangeIngestor {

  private final BidListCollector collector;
  private final BidNoticeCleaner cleaner;
  private final BidNoticeSaver saver;
  private final BidNoticeMapper noticeMapper;

  public BidRangeIngestor(
      BidListCollector collector,
      BidNoticeCleaner cleaner,
      BidNoticeSaver saver,
      BidNoticeMapper noticeMapper) {
    this.collector = collector;
    this.cleaner = cleaner;
    this.saver = saver;
    this.noticeMapper = noticeMapper;
  }

  public IngestResult ingest(CollectRange range) {
    CollectedBids collected = collector.collect(range.startParam(), range.endParam());
    List<CleanedBidNotice> cleaned = collected.items().stream().map(cleaner::clean).toList();
    SaveResult saveResult = saver.save(cleaned);
    noticeMapper.markCanceledNotices();
    return new IngestResult(
        collected.callCount(),
        saveResult.saved(),
        saveResult.skipped(),
        saveResult.inserted(),
        saveResult.updated());
  }

  /** 정기 회차용: 재시도·건수를 누적기에 쌓는다. 건수는 저장 직후, 취소 반영 전에 쌓는다. */
  public IngestResult ingest(CollectRange range, CollectTally tally) {
    CollectedBids collected =
        collector.collect(range.startParam(), range.endParam(), tally.retryCounter());
    List<CleanedBidNotice> cleaned = collected.items().stream().map(cleaner::clean).toList();
    SaveResult saveResult = saver.save(cleaned);
    tally.add(saveResult.inserted(), saveResult.updated(), saveResult.skipped());
    noticeMapper.markCanceledNotices();
    return new IngestResult(
        collected.callCount(),
        saveResult.saved(),
        saveResult.skipped(),
        saveResult.inserted(),
        saveResult.updated());
  }
}
