package com.ssafy.bidalarm.board.dto;

import java.time.LocalDateTime;

/** 글 한 행과 글쓴이·회사 정보. FR-BOARD-01.1 (글쓴이 이름·이메일은 읽지 않는다) */
public record PostRow(
    Long id,
    String category,
    String title,
    String content,
    Long memberId,
    String memberStatus,
    Long companyId,
    String companyName,
    String bidNoticeNo,
    String bidTitle,
    String bidDemandAgencyName,
    Long bidEstimatedPrice,
    Long bidBudgetAmount,
    LocalDateTime bidCloseAt,
    String bidStatus,
    LocalDateTime createdAt,
    LocalDateTime updatedAt) {}
