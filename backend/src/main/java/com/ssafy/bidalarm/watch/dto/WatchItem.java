package com.ssafy.bidalarm.watch.dto;

import com.ssafy.bidalarm.bid.dto.BidSummary;
import java.time.LocalDateTime;

/**
 * 내 찜 목록 한 줄. FR-WATCH-03.1
 *
 * <p>공고 찜만 나온다(targetType BID, preSpec null). closed·canceled는 FR-WATCH-03.2가 채울 때까지 false다.
 */
public record WatchItem(
    long watchId,
    String targetType,
    BidSummary bid,
    Object preSpec,
    String memo,
    String stage,
    LocalDateTime gaveUpAt,
    LocalDateTime closeAt,
    boolean closed,
    boolean canceled) {}
