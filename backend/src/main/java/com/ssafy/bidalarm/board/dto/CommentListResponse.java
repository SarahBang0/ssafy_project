package com.ssafy.bidalarm.board.dto;

import java.util.List;

/** 댓글 목록 응답. FR-BOARD-04.1 */
public record CommentListResponse(List<CommentItem> items) {}
