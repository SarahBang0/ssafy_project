package com.ssafy.bidalarm.plan.mapper;

import com.ssafy.bidalarm.plan.domain.PlanWatchRow;
import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 찜 포기·되돌리기. FR-PLAN-01.5 (껍데기 — Green에서 채운다) */
@Mapper
public interface PlanGiveUpMapper {

  /** 그 회사의 아직 포기하지 않은 찜에 포기 시각과 updated_by를 쓴다. 바뀐 행 수를 돌려준다. */
  int giveUp(
      @Param("watchId") long watchId,
      @Param("companyId") long companyId,
      @Param("memberId") long memberId,
      @Param("gaveUpAt") LocalDateTime gaveUpAt);

  /** 그 회사의 포기한 찜의 포기 시각을 지우고 updated_by를 쓴다. 바뀐 행 수를 돌려준다. */
  int restore(
      @Param("watchId") long watchId,
      @Param("companyId") long companyId,
      @Param("memberId") long memberId);

  /** 그 회사의 찜 한 행을 다시 읽는다. 없으면 null. */
  PlanWatchRow findWatch(@Param("watchId") long watchId, @Param("companyId") long companyId);
}
