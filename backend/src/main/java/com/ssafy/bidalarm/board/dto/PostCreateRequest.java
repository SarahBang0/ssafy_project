package com.ssafy.bidalarm.board.dto;

/** 글 쓰기 요청. 모르는 키는 무시한다. FR-BOARD-01.2 */
public record PostCreateRequest(String category, String title, String content, String bidNo) {}
