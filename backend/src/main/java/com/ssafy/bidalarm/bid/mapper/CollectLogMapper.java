package com.ssafy.bidalarm.bid.mapper;

import java.time.LocalDateTime;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface CollectLogMapper {

  /** job_type=BID, status=SUCCESS 중 range_end 최댓값. 없으면 empty. FR-BID-01.1 */
  Optional<LocalDateTime> findLastBidSuccessEnd();

  /** BID·SUCCESS 한 행을 쓴다 (finished_at·error_* 는 NULL). FR-DATA-01.5 */
  void insertBidSuccess(
      @Param("rangeStart") LocalDateTime rangeStart,
      @Param("rangeEnd") LocalDateTime rangeEnd,
      @Param("startedAt") LocalDateTime startedAt);
}
