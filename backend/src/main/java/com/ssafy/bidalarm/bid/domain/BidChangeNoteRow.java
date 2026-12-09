package com.ssafy.bidalarm.bid.domain;

import java.time.LocalDateTime;

/** bid_change_note 한 행. FR-AI-06.5 */
public record BidChangeNoteRow(
    String bidNo, String bidOrd, String noteText, LocalDateTime madeAt) {}
