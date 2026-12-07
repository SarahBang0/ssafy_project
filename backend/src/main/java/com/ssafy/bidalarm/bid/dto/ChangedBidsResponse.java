package com.ssafy.bidalarm.bid.dto;

import java.util.List;

/** 변경된 적 있는 공고번호 목록. FR-BID-05.4 */
public record ChangedBidsResponse(List<String> changedBidNos) {}
