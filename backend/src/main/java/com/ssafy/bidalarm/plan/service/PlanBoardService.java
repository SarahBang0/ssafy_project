package com.ssafy.bidalarm.plan.service;

import com.ssafy.bidalarm.bid.mapper.CollectLogMapper;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.plan.dto.PlanBoardResponse;
import com.ssafy.bidalarm.plan.mapper.PlanBoardMapper;
import com.ssafy.bidalarm.watch.mapper.WatchListMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** 보드 조립. FR-PLAN-01.1·01.2 */
@Service
public class PlanBoardService {

  private static final Logger log = LoggerFactory.getLogger(PlanBoardService.class);
  private static final ZoneId KST = ZoneId.of("Asia/Seoul");

  private final PlanBoardMapper planBoardMapper;
  private final WatchListMapper watchListMapper;
  private final CollectLogMapper collectLogMapper;
  private final Clock clock;

  public PlanBoardService(
      PlanBoardMapper planBoardMapper,
      WatchListMapper watchListMapper,
      CollectLogMapper collectLogMapper,
      Clock clock) {
    this.planBoardMapper = planBoardMapper;
    this.watchListMapper = watchListMapper;
    this.collectLogMapper = collectLogMapper;
    this.clock = clock;
  }

  public PlanBoardResponse board(AuthMember member) {
    long companyId = member.companyId();
    warnBrokenWatches(companyId);
    // 요청당 한 번만 읽어 정렬과 closed에 같은 now를 쓴다. 서버 시계가 UTC여도 KST 벽시계 (FR-PLAN-01.2)
    LocalDateTime now = LocalDateTime.ofInstant(clock.instant(), KST);
    return new PlanBoardResponse(
        planBoardMapper.findBoard(companyId, now),
        collectLogMapper.findLastBidSuccessEnd().orElse(null));
  }

  /** 공고 행이 없는 찜은 보드에서 빠진다. 데이터 이상이라 한 건마다 WARN 한 줄을 남긴다. */
  private void warnBrokenWatches(long companyId) {
    watchListMapper
        .findBidWatchesWithoutNotice(companyId)
        .forEach(
            broken ->
                log.warn("공고 행이 없는 찜을 보드에서 뺀다. watchId={} bidNo={}", broken.id(), broken.bidNo()));
  }
}
