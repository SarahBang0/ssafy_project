package com.ssafy.bidalarm.board.dto;

import java.time.LocalDateTime;

/** 댓글 고치기 저장 값. FR-BOARD-04.5 */
public record CommentUpdate(long commentId, long memberId, String content, LocalDateTime now) {}
