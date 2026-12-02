package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.mapper.CollectLogMapper;
import java.time.LocalDateTime;
import org.springframework.stereotype.Service;

/** 수집 이력(collect_log) 기록기. 공고·사전규격 공통. FR-DATA-05.1 */
@Service
public class CollectLogRecorder {

  private final CollectLogMapper mapper;

  public CollectLogRecorder(CollectLogMapper mapper) {
    this.mapper = mapper;
  }

  public long start(
      CollectJobType jobType,
      LocalDateTime rangeStart,
      LocalDateTime rangeEnd,
      LocalDateTime startedAt) {
    throw new UnsupportedOperationException("미구현");
  }

  public void succeed(
      long id,
      int insertedCount,
      int updatedCount,
      int failedCount,
      int retryCount,
      LocalDateTime finishedAt) {
    throw new UnsupportedOperationException("미구현");
  }

  public void fail(
      long id,
      String errorCode,
      String errorMessage,
      int insertedCount,
      int updatedCount,
      int failedCount,
      int retryCount,
      LocalDateTime finishedAt) {
    throw new UnsupportedOperationException("미구현");
  }
}
