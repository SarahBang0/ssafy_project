package com.ssafy.bidalarm.board.service;

import com.ssafy.bidalarm.board.dto.CommentItem;
import com.ssafy.bidalarm.board.dto.CommentRow;
import com.ssafy.bidalarm.board.dto.PostAuthor;
import com.ssafy.bidalarm.global.auth.AuthMember;
import java.util.List;

/** 댓글 한 행을 응답 항목으로 바꾼다. 목록과 댓글 쓰기가 같이 쓴다. FR-BOARD-04.1·04.3 */
final class CommentItems {

  private CommentItems() {}

  static CommentItem toItem(CommentRow row, AuthMember viewer, List<CommentItem> replies) {
    if (row.deletedAt() != null) {
      return new CommentItem(
          row.id(), row.parentId(), null, null, false, true, null, null, replies);
    }
    PostAuthor author = PostAuthor.of(row.memberStatus(), row.companyId(), row.companyName());
    boolean mine = !author.withdrawn() && viewer != null && viewer.memberId() == row.memberId();
    return new CommentItem(
        row.id(),
        row.parentId(),
        row.content(),
        author,
        mine,
        false,
        row.createdAt(),
        row.updatedAt(),
        replies);
  }
}
