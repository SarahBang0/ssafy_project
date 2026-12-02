package com.ssafy.bidalarm.plan.mapper;

import com.ssafy.bidalarm.plan.dto.PlanCard;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 보드 조회. FR-PLAN-01.1 */
@Mapper
public interface PlanBoardMapper {

  /** 그 회사의 포기하지 않은 공고 찜을 최신 차수 공고와 묶고, 찜별 체크리스트 완료·전체 수를 한 번의 집계로 붙여 돌려준다. 공고 행이 없는 찜은 빠진다. */
  List<PlanCard> findBoard(@Param("companyId") long companyId);
}
