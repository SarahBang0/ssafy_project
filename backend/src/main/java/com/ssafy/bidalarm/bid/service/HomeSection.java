package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import java.util.List;

/** 홈 화면 구역 하나: 전체 건수와 앞쪽 몇 건. */
public record HomeSection(long totalCount, List<BidNotice> items) {}
