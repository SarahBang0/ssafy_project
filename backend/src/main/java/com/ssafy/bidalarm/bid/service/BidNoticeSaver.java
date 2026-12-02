package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.domain.CleanedBidNotice;
import com.ssafy.bidalarm.bid.mapper.BidNoticeMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 정제된 공고를 (공고번호, 차수)로 중복 없이 저장한다 (FR-DATA-01.4). */
@Service
public class BidNoticeSaver {

  private static final Logger log = LoggerFactory.getLogger(BidNoticeSaver.class);

  private final BidNoticeMapper mapper;
  private final Clock clock;

  public BidNoticeSaver(BidNoticeMapper mapper, Clock clock) {
    this.mapper = mapper;
    this.clock = clock;
  }

  @Transactional
  public SaveResult save(List<CleanedBidNotice> notices) {
    LocalDateTime collectedAt = LocalDateTime.now(clock);
    int saved = 0;
    int skipped = 0;
    int inserted = 0;
    int updated = 0;
    int index = 0;
    for (CleanedBidNotice notice : notices) {
      index++;
      if (!notice.hasRequired()) {
        skipped++;
        log.warn("필수값이 없는 공고를 건너뜀: {}", notice.bidNo() != null ? notice.bidNo() : "목록 순번 " + index);
        continue;
      }
      Optional<CleanedBidNotice> existing =
          mapper.findCleanedByKey(notice.bidNo(), notice.bidOrd());
      if (existing.isEmpty()) {
        inserted++;
      } else if (!withoutRaw(existing.get()).equals(withoutRaw(notice))) {
        updated++;
      }
      mapper.insertBidIgnore(notice.bidNo());
      mapper.upsertNotice(notice, collectedAt);
      saved++;
    }
    return new SaveResult(saved, skipped, inserted, updated);
  }

  /** raw_json은 비교에서 뺀다 (정제 칼럼 24칸만 비교). */
  private static CleanedBidNotice withoutRaw(CleanedBidNotice n) {
    return new CleanedBidNotice(
        n.bidNo(),
        n.bidOrd(),
        n.noticeKind(),
        n.isRenotice(),
        n.prevBidNo(),
        n.title(),
        n.demandAgencyCode(),
        n.demandAgencyName(),
        n.noticeAgencyCode(),
        n.noticeAgencyName(),
        n.estimatedPrice(),
        n.budgetAmount(),
        n.noticedAt(),
        n.closeAt(),
        n.openAt(),
        n.registeredAt(),
        n.contractMethod(),
        n.awardMethodCode(),
        n.awardMethodName(),
        n.categoryNo(),
        n.categoryName(),
        n.categoryLrgName(),
        n.categoryMidName(),
        n.detailUrl(),
        null);
  }
}
