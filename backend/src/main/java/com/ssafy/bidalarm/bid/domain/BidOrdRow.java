package com.ssafy.bidalarm.bid.domain;

import java.time.LocalDateTime;

public record BidOrdRow(String bidOrd, BidStatus status, LocalDateTime registeredAt) {}
