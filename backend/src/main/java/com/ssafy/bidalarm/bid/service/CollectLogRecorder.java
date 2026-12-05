package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.mapper.CollectLogMapper;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** 수집 이력(collect_log) 기록기. 공고·사전규격 공통. FR-DATA-05.1 */
@Service
public class CollectLogRecorder {

  private static final Logger log = LoggerFactory.getLogger(CollectLogRecorder.class);
  private static final int MAX_MESSAGE = 1000;
  private static final String LEFT_RUNNING_MESSAGE = "끝나지 않은 채 앱이 다시 시작됨";

  private final CollectLogMapper mapper;

  public CollectLogRecorder(CollectLogMapper mapper) {
    this.mapper = mapper;
  }

  public long start(
      CollectJobType jobType,
      LocalDateTime rangeStart,
      LocalDateTime rangeEnd,
      LocalDateTime startedAt) {
    Map<String, Object> params = new HashMap<>();
    params.put("jobType", jobType.name());
    params.put("rangeStart", sec(rangeStart));
    params.put("rangeEnd", sec(rangeEnd));
    params.put("startedAt", sec(startedAt));
    mapper.insertRunning(params);
    return ((Number) params.get("id")).longValue();
  }

  public void succeed(
      long id,
      int insertedCount,
      int updatedCount,
      int failedCount,
      int retryCount,
      LocalDateTime finishedAt) {
    int changed =
        mapper.updateSuccess(
            id, insertedCount, updatedCount, failedCount, retryCount, sec(finishedAt));
    warnIfIgnored(changed, id);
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
    int changed =
        mapper.updateFailed(
            id,
            errorCode,
            truncate(errorMessage),
            insertedCount,
            updatedCount,
            failedCount,
            retryCount,
            sec(finishedAt));
    warnIfIgnored(changed, id);
  }

  /** 앱 시작 때 남은 RUNNING 을 FAILED 로 정리한다. 정리한 행 수. FR-DATA-05.8 */
  public int failLeftRunning(LocalDateTime finishedAt) {
    int changed = mapper.failAllRunning(LEFT_RUNNING_MESSAGE, sec(finishedAt));
    if (changed > 0) {
      log.warn("남은 RUNNING {}건을 FAILED로 정리했습니다 (앱 재시작)", changed);
    }
    return changed;
  }

  private void warnIfIgnored(int changed, long id) {
    if (changed == 0) {
      log.warn("수집 이력 끝내기 무시: RUNNING 행이 아니거나 없음 (id={})", id);
    }
  }

  private static LocalDateTime sec(LocalDateTime t) {
    return t == null ? null : t.truncatedTo(ChronoUnit.SECONDS);
  }

  private static String truncate(String message) {
    if (message == null || message.length() <= MAX_MESSAGE) {
      return message;
    }
    int end = MAX_MESSAGE;
    if (Character.isHighSurrogate(message.charAt(end - 1))) {
      end--;
    }
    return message.substring(0, end);
  }
}
