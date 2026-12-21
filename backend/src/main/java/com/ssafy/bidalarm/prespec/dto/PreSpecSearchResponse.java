package com.ssafy.bidalarm.prespec.dto;

import java.time.LocalDateTime;
import java.util.List;

/** 사전규격 검색 응답. FR-BID-02.35 */
public record PreSpecSearchResponse(
    List<PreSpecSummary> items, int page, int size, long totalCount, LocalDateTime collectedAt) {}
