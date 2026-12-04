package com.ssafy.bidalarm.board.dto;

/** 댓글 쓰기 요청. 모르는 키는 무시한다. parentId가 있으면 답글. FR-BOARD-04.3·04.4 */
public record CommentCreateRequest(String content, Long parentId) {}
