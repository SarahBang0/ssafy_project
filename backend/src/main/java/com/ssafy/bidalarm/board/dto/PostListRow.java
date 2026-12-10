package com.ssafy.bidalarm.board.dto;

import java.time.LocalDateTime;

/** 글 목록의 한 행. 본문·글쓴이 이름·이메일은 읽지 않는다. FR-BOARD-02.1 */
public record PostListRow(
    Long id,
    String category,
    String title,
    String memberStatus,
    Long companyId,
    String companyName,
    String bidNoticeNo,
    String bidTitle,
    String bidStatus,
    LocalDateTime createdAt,
    long commentCount) {}
