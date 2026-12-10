package com.ssafy.bidalarm.board.dto;

import java.time.LocalDateTime;

/** 글 목록의 한 줄. FR-BOARD-02.1 */
public record PostListItem(
    long postId,
    String category,
    String title,
    PostAuthor author,
    PostListBid bid,
    LocalDateTime createdAt,
    long commentCount) {}
