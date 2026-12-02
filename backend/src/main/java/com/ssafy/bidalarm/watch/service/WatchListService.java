package com.ssafy.bidalarm.watch.service;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.domain.BidStatus;
import com.ssafy.bidalarm.bid.dto.BidSummary;
import com.ssafy.bidalarm.bid.mapper.CollectLogMapper;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.prespec.dto.PreSpecSummary;
import com.ssafy.bidalarm.watch.domain.WatchRow;
import com.ssafy.bidalarm.watch.dto.WatchItem;
import com.ssafy.bidalarm.watch.dto.WatchListResponse;
import com.ssafy.bidalarm.watch.mapper.WatchListMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * 내 찜 목록 조립. FR-WATCH-03.1·03.4
 *
 * <p>마감 지남(closed)·취소됨(canceled)은 FR-WATCH-03.2. 현재 시각은 요청마다 한 번만 읽는다.
 *
 * <p>마감순 정렬과 쪽 나누기는 DB가 한다 (FR-WATCH-03.3). 공고 찜과 사전규격 찜은 한 쿼리로 합쳐 같이 정렬된다 (FR-WATCH-03.4).
 */
@Service
public class WatchListService {

  private static final Logger log = LoggerFactory.getLogger(WatchListService.class);

  private static final int FIRST_PAGE = 1;
  private static final String TARGET_BID = "BID";
  private static final String TARGET_PRE_SPEC = "PRE_SPEC";
  private static final ZoneId KST = ZoneId.of("Asia/Seoul");

  private final WatchListMapper mapper;
  private final CollectLogMapper collectLogMapper;
  private final Clock clock;

  public WatchListService(WatchListMapper mapper, CollectLogMapper collectLogMapper, Clock clock) {
    this.mapper = mapper;
    this.collectLogMapper = collectLogMapper;
    this.clock = clock;
  }

  public WatchListResponse list(AuthMember member, int page, int size) {
    long companyId = member.companyId();
    // 요청당 한 번만 읽어 모든 항목에 같은 now를 쓴다. 서버 시계가 UTC여도 KST
    LocalDateTime now = LocalDateTime.ofInstant(clock.instant(), KST);
    if (page == FIRST_PAGE) {
      warnBrokenWatches(companyId);
    }
    // 건너뛸 개수는 long으로: page가 int 최댓값이어도 넘치지 않는다
    long offset = (long) (page - 1) * size;
    List<WatchItem> items =
        mapper.findWatches(companyId, now, size, offset).stream()
            .map(row -> toItem(row, now))
            .toList();
    return new WatchListResponse(
        items,
        page,
        size,
        mapper.countWatches(companyId),
        collectLogMapper.findLastBidSuccessEnd().orElse(null));
  }

  /** 공고 행이 없는 찜은 목록에서 빠진다. 데이터 이상이라 한 건마다 WARN 한 줄을 남긴다 (1쪽 요청일 때만 부른다). */
  private void warnBrokenWatches(long companyId) {
    mapper
        .findBidWatchesWithoutNotice(companyId)
        .forEach(
            broken ->
                log.warn("공고 행이 없는 찜을 목록에서 뺀다. watchId={} bidNo={}", broken.id(), broken.bidNo()));
  }

  private WatchItem toItem(WatchRow row, LocalDateTime now) {
    return TARGET_PRE_SPEC.equals(row.getTargetType())
        ? toPreSpecItem(row, now)
        : toBidItem(row, now);
  }

  private WatchItem toBidItem(WatchRow row, LocalDateTime now) {
    BidNotice notice = row.getBid();
    BidSummary card = BidSummary.from(notice);
    BidSummary watched =
        new BidSummary(
            card.bidNoticeNo(),
            card.bidNoticeOrd(),
            card.title(),
            card.demandAgencyName(),
            card.estimatedPrice(),
            card.budgetAmount(),
            card.closeAt(),
            card.noticeKind(),
            card.isNegotiation(),
            true);
    return new WatchItem(
        row.getWatchId(),
        TARGET_BID,
        watched,
        null,
        row.getMemo(),
        row.getStatus(),
        row.getGaveUpAt(),
        watched.closeAt(),
        watched.closeAt() != null && watched.closeAt().isBefore(now),
        notice.getStatus() == BidStatus.CANCELED);
  }

  /** 사전규격 찜: closeAt은 의견 등록 마감이고, 마감이 없으면 closed는 false다. 취소 개념이 없어 canceled는 false. */
  private WatchItem toPreSpecItem(WatchRow row, LocalDateTime now) {
    PreSpecSummary card = PreSpecSummary.from(row.getPreSpec(), true);
    LocalDateTime closeAt = card.opinionCloseAt();
    return new WatchItem(
        row.getWatchId(),
        TARGET_PRE_SPEC,
        null,
        card,
        row.getMemo(),
        row.getStatus(),
        row.getGaveUpAt(),
        closeAt,
        closeAt != null && closeAt.isBefore(now),
        false);
  }
}
