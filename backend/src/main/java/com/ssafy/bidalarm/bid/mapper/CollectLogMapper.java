package com.ssafy.bidalarm.bid.mapper;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface CollectLogMapper {

  /** job_type=BID, status=SUCCESS 중 range_end 최댓값. 없으면 empty. FR-BID-01.1 */
  Optional<LocalDateTime> findLastBidSuccessEnd();

  /** job_type=PRE_SPEC, status=SUCCESS 중 range_end 최댓값. 없으면 empty. FR-DATA-09.5 */
  Optional<LocalDateTime> findLastPreSpecSuccessEnd();

  /** job_type=BID_LIMIT, status=SUCCESS 중 range_end 최댓값. 없으면 empty. FR-DATA-07.5 */
  Optional<LocalDateTime> findLastBidLimitSuccessEnd();

  /**
   * RUNNING 행을 쓴다. 키 jobType·rangeStart·rangeEnd·startedAt 을 받고, 생성된 id 를 "id" 키로 채워 준다.
   * FR-DATA-05.1
   */
  int insertRunning(Map<String, Object> params);

  /** RUNNING 행만 SUCCESS 로 바꾼다. 바뀐 행 수를 돌려준다. FR-DATA-05.1 */
  int updateSuccess(
      @Param("id") long id,
      @Param("insertedCount") int insertedCount,
      @Param("updatedCount") int updatedCount,
      @Param("failedCount") int failedCount,
      @Param("retryCount") int retryCount,
      @Param("finishedAt") LocalDateTime finishedAt);

  /** RUNNING 행만 FAILED 로 바꾼다. 바뀐 행 수를 돌려준다. FR-DATA-05.1 */
  int updateFailed(
      @Param("id") long id,
      @Param("errorCode") String errorCode,
      @Param("errorMessage") String errorMessage,
      @Param("insertedCount") int insertedCount,
      @Param("updatedCount") int updatedCount,
      @Param("failedCount") int failedCount,
      @Param("retryCount") int retryCount,
      @Param("finishedAt") LocalDateTime finishedAt);

  /** 남은 RUNNING 행을 모두 FAILED 로 바꾼다. 바뀐 행 수를 돌려준다. FR-DATA-05.8 */
  int failAllRunning(
      @Param("errorMessage") String errorMessage, @Param("finishedAt") LocalDateTime finishedAt);

  /** job_type=BID_LIMIT, status=SUCCESS 행의 [range_start, range_end]가 at을 덮는지. FR-BID-06.3 */
  boolean existsBidLimitSuccessCovering(@Param("at") LocalDateTime at);
}
