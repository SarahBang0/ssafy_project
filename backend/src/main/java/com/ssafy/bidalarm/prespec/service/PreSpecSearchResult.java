package com.ssafy.bidalarm.prespec.service;

import com.ssafy.bidalarm.prespec.domain.PreSpec;
import java.util.List;

/** 사전규격 검색 결과. FR-BID-02.34 */
public record PreSpecSearchResult(long totalCount, List<PreSpec> items) {}
