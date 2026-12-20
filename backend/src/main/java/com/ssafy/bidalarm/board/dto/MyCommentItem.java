package com.ssafy.bidalarm.board.dto;

import java.time.LocalDateTime;

/** 내 댓글 한 줄. FR-MYPAGE-02.2 */
public record MyCommentItem(
    long commentId,
    long postId,
    String postTitle,
    String summaryLine,
    LocalDateTime createdAt,
    LocalDateTime updatedAt) {}
