package com.ssafy.bidalarm.admin.service;

import com.ssafy.bidalarm.admin.domain.CollectLogRow;
import com.ssafy.bidalarm.admin.dto.CollectLogItem;
import com.ssafy.bidalarm.admin.dto.CollectLogListResponse;
import com.ssafy.bidalarm.admin.mapper.CollectLogListMapper;
import java.time.Duration;
import java.util.List;
import org.springframework.stereotype.Service;

/** 수집 이력 목록 (FR-ADMIN-01.2). */
@Service
public class CollectLogListService {

  private static final int MAX_MESSAGE = 200;

  private final CollectLogListMapper mapper;

  public CollectLogListService(CollectLogListMapper mapper) {
    this.mapper = mapper;
  }

  public CollectLogListResponse list(String jobType, String status, int page, int size) {
    long offset = (long) (page - 1) * size;
    List<CollectLogItem> items =
        mapper.findPage(jobType, status, size, offset).stream().map(this::toItem).toList();
    return new CollectLogListResponse(items, page, size, mapper.count(jobType, status));
  }

  private CollectLogItem toItem(CollectLogRow r) {
    Long duration =
        r.finishedAt() == null
            ? null
            : Duration.between(r.startedAt(), r.finishedAt()).getSeconds();
    return new CollectLogItem(
        r.id(),
        r.jobType(),
        r.status(),
        r.rangeStart(),
        r.rangeEnd(),
        r.insertedCount(),
        r.updatedCount(),
        r.failedCount(),
        r.retryCount(),
        r.errorCode(),
        truncate(r.errorMessage()),
        r.startedAt(),
        r.finishedAt(),
        duration);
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
