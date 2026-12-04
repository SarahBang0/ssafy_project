package com.ssafy.bidalarm.board.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.LocalDateTime;
import java.util.List;

/** 댓글 한 줄. 답글에는 replies 키가 없고 최상위에는 늘 있다. FR-BOARD-04.1 */
public record CommentItem(
    long commentId,
    Long parentId,
    String content,
    PostAuthor author,
    boolean mine,
    boolean deleted,
    LocalDateTime createdAt,
    LocalDateTime updatedAt,
    @JsonInclude(JsonInclude.Include.NON_NULL) List<CommentItem> replies) {}
