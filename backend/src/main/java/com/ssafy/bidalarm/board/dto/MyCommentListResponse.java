package com.ssafy.bidalarm.board.dto;

import java.util.List;

/** 내 댓글 목록 한 쪽. FR-MYPAGE-02.2 */
public record MyCommentListResponse(
    List<MyCommentItem> items, int page, int size, long totalCount) {}
