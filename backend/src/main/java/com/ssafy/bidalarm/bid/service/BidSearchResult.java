package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import java.util.List;

/** 공고 검색 결과. FR-BID-02.1 */
public record BidSearchResult(long totalCount, List<BidNotice> items) {}
