package com.ssafy.bidalarm.bid.domain;

import java.time.LocalDateTime;

/** bid_summary 한 행. FR-AI-02.5 */
public record BidSummaryRow(String bidNo, String bidOrd, String linesJson, LocalDateTime madeAt) {}
