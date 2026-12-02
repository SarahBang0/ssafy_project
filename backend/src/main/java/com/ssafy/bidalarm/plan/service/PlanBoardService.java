package com.ssafy.bidalarm.plan.service;

import com.ssafy.bidalarm.bid.mapper.CollectLogMapper;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.plan.dto.PlanBoardResponse;
import com.ssafy.bidalarm.plan.mapper.PlanBoardMapper;
import com.ssafy.bidalarm.watch.mapper.WatchListMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** 보드 조립. FR-PLAN-01.1 */
@Service
public class PlanBoardService {

  private static final Logger log = LoggerFactory.getLogger(PlanBoardService.class);

  private final PlanBoardMapper planBoardMapper;
  private final WatchListMapper watchListMapper;
  private final CollectLogMapper collectLogMapper;

  public PlanBoardService(
      PlanBoardMapper planBoardMapper,
      WatchListMapper watchListMapper,
      CollectLogMapper collectLogMapper) {
    this.planBoardMapper = planBoardMapper;
    this.watchListMapper = watchListMapper;
    this.collectLogMapper = collectLogMapper;
  }

  public PlanBoardResponse board(AuthMember member) {
    long companyId = member.companyId();
    warnBrokenWatches(companyId);
    return new PlanBoardResponse(
        planBoardMapper.findBoard(companyId),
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
