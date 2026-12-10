package com.ssafy.bidalarm.watch.dto;

import java.time.LocalDateTime;
import java.util.List;

/** 내 찜 목록 응답 data. FR-WATCH-03.1·03.9 */
public record WatchListResponse(
    List<WatchItem> items,
    int page,
    int size,
    long totalCount,
    LocalDateTime collectedAt,
    WatchCounts counts) {}
