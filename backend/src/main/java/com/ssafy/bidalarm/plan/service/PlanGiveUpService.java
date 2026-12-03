package com.ssafy.bidalarm.plan.service;

import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.plan.domain.PlanWatchRow;
import com.ssafy.bidalarm.plan.dto.PlanGiveUpResponse;
import com.ssafy.bidalarm.plan.dto.PlanRestoreResponse;
import com.ssafy.bidalarm.plan.mapper.PlanGiveUpMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import org.springframework.stereotype.Service;

/** 찜 포기·되돌리기. FR-PLAN-01.5 */
@Service
public class PlanGiveUpService {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");

  private final PlanGiveUpMapper planGiveUpMapper;
  private final Clock clock;

  public PlanGiveUpService(PlanGiveUpMapper planGiveUpMapper, Clock clock) {
    this.planGiveUpMapper = planGiveUpMapper;
    this.clock = clock;
  }

  public PlanGiveUpResponse giveUp(AuthMember authMember, long watchId) {
    // 초 아래는 버린다 (MySQL DATETIME 반올림 방지)
    LocalDateTime now = LocalDateTime.now(clock.withZone(KST)).truncatedTo(ChronoUnit.SECONDS);
    // 아직 포기하지 않은 것만 갱신하므로 이미 포기했으면 먼저 온 시각이 남는다
    planGiveUpMapper.giveUp(watchId, authMember.companyId(), authMember.memberId(), now);
    PlanWatchRow row = readWatch(authMember, watchId);
    return new PlanGiveUpResponse(watchId, row.gaveUpAt());
  }

  public PlanRestoreResponse restore(AuthMember authMember, long watchId) {
    planGiveUpMapper.restore(watchId, authMember.companyId(), authMember.memberId());
    PlanWatchRow row = readWatch(authMember, watchId);
    return new PlanRestoreResponse(watchId, row.stage(), row.gaveUpAt());
  }

  private PlanWatchRow readWatch(AuthMember authMember, long watchId) {
    PlanWatchRow row = planGiveUpMapper.findWatch(watchId, authMember.companyId());
    if (row == null) {
      throw new BusinessException(ErrorCode.WATCH_NOT_FOUND);
    }
    return row;
  }
}
