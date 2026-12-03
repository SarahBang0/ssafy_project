package com.ssafy.bidalarm.admin.dto;

import java.time.LocalDateTime;

/** 수집 이력 한 줄 (FR-ADMIN-01.2). */
public record CollectLogItem(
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
    LocalDateTime finishedAt,
    Long durationSeconds) {}
