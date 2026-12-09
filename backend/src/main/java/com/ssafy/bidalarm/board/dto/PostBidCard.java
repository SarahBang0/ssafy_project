package com.ssafy.bidalarm.board.dto;

import java.time.LocalDateTime;

/** 글에 붙은 공고의 최신 차수 카드. FR-BOARD-03.2 */
public record PostBidCard(
    String bidNoticeNo,
    String title,
    String demandAgencyName,
    Long estimatedPrice,
    Long budgetAmount,
    LocalDateTime closeAt,
    String status) {}
