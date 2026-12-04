package com.ssafy.bidalarm.board.dto;

import java.util.List;

/** 댓글 목록 응답. FR-BOARD-04.1·04.2 */
public record CommentListResponse(
    List<CommentItem> items, int page, int size, long totalCount, long commentCount) {}
