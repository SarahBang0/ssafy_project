package com.ssafy.bidalarm.bid.domain;

import java.time.LocalDateTime;
import java.util.List;

public record BidChangeStep(
    String bidNoticeOrd, String prevBidOrd, LocalDateTime changedAt, List<BidChange> changes) {}
