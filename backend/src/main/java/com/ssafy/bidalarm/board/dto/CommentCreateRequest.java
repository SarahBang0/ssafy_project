package com.ssafy.bidalarm.board.dto;

/** 댓글 쓰기 요청. 모르는 키는 무시한다. FR-BOARD-04.3 */
public record CommentCreateRequest(String content) {}
