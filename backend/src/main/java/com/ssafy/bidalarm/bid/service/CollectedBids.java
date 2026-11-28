package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.global.client.G2bBidNotice;
import java.util.List;

/** 한 구간을 끝 페이지까지 받은 결과. */
public record CollectedBids(List<G2bBidNotice> items, int callCount) {}
