package com.ssafy.bidalarm.agency.dto;

import com.ssafy.bidalarm.bid.dto.BidSummary;
import java.util.List;

/** 기관 상세의 공고 목록 한 구역(최대 10개 + 전체 건수). FR-REVIEW-01.3 */
public record AgencyBidList(List<BidSummary> items, long totalCount) {}
