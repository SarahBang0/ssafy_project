package com.ssafy.bidalarm.board.dto;

import java.time.LocalDateTime;

/** 글 하나의 응답 모양. FR-BOARD-01.1 */
public record PostDetail(
    long postId,
    String category,
    String title,
    String content,
    PostAuthor author,
    boolean mine,
    LocalDateTime createdAt,
    LocalDateTime updatedAt) {}
