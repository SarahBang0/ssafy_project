package com.ssafy.bidalarm.bid.domain;

import java.time.LocalDateTime;

/** 저장한 개찰결과의 머리 한 행(FR-BID-07.2). */
public record BidOpeningHead(Long id, BidOpeningStatus status, LocalDateTime fetchedAt) {}
