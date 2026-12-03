package com.ssafy.bidalarm.admin.domain;

import java.time.LocalDateTime;

/** collect_log 한 행 (FR-ADMIN-01.2). */
public record CollectLogRow(
    long id,
    String jobType,
    String status,
    LocalDateTime rangeStart,
    LocalDateTime rangeEnd,
    int insertedCount,
    int updatedCount,
    int failedCount,
    int retryCount,
    String errorCode,
    String errorMessage,
    LocalDateTime startedAt,
    LocalDateTime finishedAt) {}
