package com.ssafy.bidalarm.board.dto;

/** 글 목록 쿼리 (FR-BOARD-02.1). 값 검사는 서비스에서 한다. */
public record PostListRequest(Integer page, Integer size, String category) {}
