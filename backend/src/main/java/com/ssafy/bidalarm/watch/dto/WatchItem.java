package com.ssafy.bidalarm.watch.dto;

import com.ssafy.bidalarm.bid.dto.BidSummary;
import com.ssafy.bidalarm.prespec.dto.PreSpecSummary;
import java.time.LocalDateTime;

/**
 * 내 찜 목록 한 줄. FR-WATCH-03.1·03.4
 *
 * <p>공고 찜은 targetType BID에 bid만, 사전규격 찜은 PRE_SPEC에 preSpec만 채운다(다른 쪽은 null). 사전규격은 closeAt이 의견 등록
 * 마감이고 canceled는 늘 false다.
 */
public record WatchItem(
    long watchId,
    String targetType,
    BidSummary bid,
    PreSpecSummary preSpec,
    String memo,
    String stage,
    LocalDateTime gaveUpAt,
    LocalDateTime closeAt,
    boolean closed,
    boolean canceled,
    boolean fromPreSpec) {}
