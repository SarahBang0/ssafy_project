package com.ssafy.bidalarm.plan.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 찜 칸 옮기기. FR-PLAN-01.4 (껍데기 — Green에서 채운다) */
@Mapper
public interface PlanStageMapper {

  /** 그 회사의 포기하지 않은 찜의 status·updated_by를 바꾼다. 바뀐 행 수를 돌려준다. */
  int updateStage(
      @Param("watchId") long watchId,
      @Param("companyId") long companyId,
      @Param("stage") String stage,
      @Param("memberId") long memberId);

  /** 그 회사의 찜이 포기 상태인지 돌려준다. 찜이 없으면 null. */
  Boolean findGaveUp(@Param("watchId") long watchId, @Param("companyId") long companyId);
}
