package com.ssafy.bidalarm.match.dto;

import com.ssafy.bidalarm.prespec.domain.PreSpec;
import java.util.List;

/** 맞춤 사전규격 조회 결과 (FR-MATCH-01.6). */
public record RecommendedPreSpecResult(long totalCount, List<PreSpec> items) {}
