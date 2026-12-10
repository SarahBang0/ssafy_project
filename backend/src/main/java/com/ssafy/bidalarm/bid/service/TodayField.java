package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import java.util.List;

/** 오늘 올라온 공고의 분야 하나: 이름, 건수, 앞쪽 몇 건. BUG-1348 */
public record TodayField(String name, long count, List<BidNotice> items) {}
