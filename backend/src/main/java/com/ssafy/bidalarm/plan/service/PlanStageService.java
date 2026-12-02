package com.ssafy.bidalarm.plan.service;

import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.plan.dto.PlanStageRequest;
import com.ssafy.bidalarm.plan.dto.PlanStageResponse;
import com.ssafy.bidalarm.plan.mapper.PlanStageMapper;
import java.util.Set;
import org.springframework.stereotype.Service;

/** 찜 칸 옮기기. FR-PLAN-01.4 */
@Service
public class PlanStageService {

  /** 허용하는 칸. trim·대소문자 보정 없이 정확히 비교한다. */
  private static final Set<String> STAGES = Set.of("PRE_SPEC", "NOTICE", "PREP", "BID", "RESULT");

  private final PlanStageMapper planStageMapper;

  public PlanStageService(PlanStageMapper planStageMapper) {
    this.planStageMapper = planStageMapper;
  }

  public PlanStageResponse moveStage(
      AuthMember authMember, long watchId, PlanStageRequest request) {
    // 입력 검증이 먼저다 (400이면 DB를 부르지 않는다)
    String stage = request == null ? null : request.stage();
    if (stage == null || !STAGES.contains(stage)) {
      throw new BusinessException(ErrorCode.INVALID_INPUT);
    }

    // 갱신 한 문장 (회사·포기 조건 포함). 같은 칸이어도 1행으로 센다
    int updated =
        planStageMapper.updateStage(watchId, authMember.companyId(), stage, authMember.memberId());
    if (updated == 1) {
      return new PlanStageResponse(watchId, stage);
    }

    // 0행이면 다시 읽어 나눈다: 행이 없으면(없음·남의 회사) 404, 있으면 갱신 때 포기 상태였으므로 409
    Boolean gaveUp = planStageMapper.findGaveUp(watchId, authMember.companyId());
    throw new BusinessException(
        gaveUp == null ? ErrorCode.WATCH_NOT_FOUND : ErrorCode.WATCH_GAVE_UP);
  }
}
