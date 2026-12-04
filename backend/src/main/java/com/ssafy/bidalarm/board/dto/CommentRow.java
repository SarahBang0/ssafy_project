package com.ssafy.bidalarm.board.dto;

import java.time.LocalDateTime;

/** 댓글 한 행과 쓴 회원·회사 정보. FR-BOARD-04.1·04.4 (쓴 회원 이름·이메일은 읽지 않는다) */
public record CommentRow(
    Long id,
    Long postId,
    Long parentId,
    String content,
    Long memberId,
    String memberStatus,
    Long companyId,
    String companyName,
    LocalDateTime deletedAt,
    LocalDateTime createdAt,
    LocalDateTime updatedAt) {}
