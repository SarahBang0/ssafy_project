package com.ssafy.bidalarm.board.dto;

import java.util.List;

/** 글 목록 한 쪽. FR-BOARD-02.1 */
public record PostListResponse(List<PostListItem> items, int page, int size, long totalCount) {}
