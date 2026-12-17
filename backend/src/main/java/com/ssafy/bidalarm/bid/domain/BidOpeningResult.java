package com.ssafy.bidalarm.bid.domain;

import java.time.LocalDateTime;
import java.util.List;

/** 저장한 개찰결과(상태·가져온 시각·줄). */
public record BidOpeningResult(
    BidOpeningStatus status, LocalDateTime fetchedAt, List<BidOpeningRow> rows) {}
