package com.ssafy.bidalarm.plan.mapper;

import com.ssafy.bidalarm.plan.dto.PlanCard;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 보드 조회. FR-PLAN-01.1·01.2·01.3 */
@Mapper
public interface PlanBoardMapper {

  /**
   * 그 회사의 포기하지 않은 공고 찜(최신 차수 공고)과 사전규격 찜을 합치고, 찜별 체크리스트 완료·전체 수를 한 번의 집계로 붙여 돌려준다. 공고 행이 없는 찜은 빠진다.
   * 마감 전 마감 임박순 → 마감 지남 최근순 → 마감 없음, 같으면 watch.id 내림차순으로 정렬해 돌려준다 (now는 KST 벽시계). FR-PLAN-01.2
   */
  List<PlanCard> findBoard(@Param("companyId") long companyId, @Param("now") LocalDateTime now);
}
