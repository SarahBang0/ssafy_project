package com.ssafy.bidalarm.board.dto;

/** 댓글 고치기 요청. content만 받고 모르는 키는 무시한다. FR-BOARD-04.5 */
public record CommentUpdateRequest(String content) {}
