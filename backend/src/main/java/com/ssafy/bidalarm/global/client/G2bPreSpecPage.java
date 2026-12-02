package com.ssafy.bidalarm.global.client;

import java.util.List;

/** 사전규격 한 쪽 조회 결과. */
public record G2bPreSpecPage(
    String resultCode, int totalCount, int pageNo, int numOfRows, List<G2bPreSpec> items) {}
