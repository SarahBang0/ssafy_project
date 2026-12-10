package com.ssafy.bidalarm.board.dto;

import java.time.LocalDateTime;

/** 글 고치기 저장 값. FR-BOARD-01.3·03.3 */
public record PostUpdate(
    long postId,
    long memberId,
    String category,
    String title,
    String content,
    String bidNo,
    LocalDateTime now) {}
