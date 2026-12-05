package com.ssafy.bidalarm.global.client;

import java.util.List;

/** 한 쪽 조회 결과. */
public record G2bBidPage(
    String resultCode, int totalCount, int pageNo, int numOfRows, List<G2bBidNotice> items) {}
