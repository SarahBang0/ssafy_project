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

  /** BID·SUCCESS 한 행을 쓴다 (finished_at·error_* 는 NULL). FR-DATA-01.5 */
  void insertBidSuccess(
      @Param("rangeStart") LocalDateTime rangeStart,
      @Param("rangeEnd") LocalDateTime rangeEnd,
      @Param("startedAt") LocalDateTime startedAt);

  /** job_type=PRE_SPEC, status=SUCCESS 중 range_end 최댓값. 없으면 empty. FR-DATA-09.5 */
  Optional<LocalDateTime> findLastPreSpecSuccessEnd();

  /** PRE_SPEC·SUCCESS 한 행을 쓴다 (finished_at·error_* 는 NULL). FR-DATA-09.5 */
  void insertPreSpecSuccess(
      @Param("rangeStart") LocalDateTime rangeStart,
      @Param("rangeEnd") LocalDateTime rangeEnd,
      @Param("startedAt") LocalDateTime startedAt);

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
}
