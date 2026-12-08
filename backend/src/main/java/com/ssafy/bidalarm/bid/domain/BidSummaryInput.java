package com.ssafy.bidalarm.bid.domain;

/** AI 서버에 넘길 요약 입력. FR-AI-02.2 */
public record BidSummaryInput(
    BidSummaryInputStatus status,
    String qualification,
    String amount,
    String amountText,
    String evaluation,
    String schedule,
    String closeText) {}
