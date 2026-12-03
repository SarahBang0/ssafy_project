package com.ssafy.bidalarm.plan.service;

import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.plan.dto.PlanGiveUpResponse;
import com.ssafy.bidalarm.plan.dto.PlanRestoreResponse;
import com.ssafy.bidalarm.plan.mapper.PlanGiveUpMapper;
import java.time.Clock;
import org.springframework.stereotype.Service;

/** 찜 포기·되돌리기. FR-PLAN-01.5 (껍데기 — Green에서 채운다) */
@Service
public class PlanGiveUpService {

  private final PlanGiveUpMapper planGiveUpMapper;
  private final Clock clock;

  public PlanGiveUpService(PlanGiveUpMapper planGiveUpMapper, Clock clock) {
    this.planGiveUpMapper = planGiveUpMapper;
    this.clock = clock;
  }

  public PlanGiveUpResponse giveUp(AuthMember authMember, long watchId) {
    throw new UnsupportedOperationException("FR-PLAN-01.5 미구현");
  }

  public PlanRestoreResponse restore(AuthMember authMember, long watchId) {
    throw new UnsupportedOperationException("FR-PLAN-01.5 미구현");
  }
}
