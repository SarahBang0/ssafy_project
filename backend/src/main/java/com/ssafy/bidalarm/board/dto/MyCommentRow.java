package com.ssafy.bidalarm.board.dto;

import java.time.LocalDateTime;

/** 내 댓글 한 줄의 DB 행. FR-MYPAGE-02.2 */
public record MyCommentRow(
    long id,
    long postId,
    String postTitle,
    String content,
    LocalDateTime createdAt,
    LocalDateTime updatedAt) {}
