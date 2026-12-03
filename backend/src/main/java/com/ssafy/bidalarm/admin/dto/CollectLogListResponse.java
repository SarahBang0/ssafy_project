package com.ssafy.bidalarm.admin.dto;

import java.util.List;

/** 수집 이력 목록 한 쪽 (FR-ADMIN-01.2). */
public record CollectLogListResponse(
    List<CollectLogItem> items, int page, int size, long totalCount) {}
