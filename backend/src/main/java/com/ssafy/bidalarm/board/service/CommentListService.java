package com.ssafy.bidalarm.board.service;

import com.ssafy.bidalarm.board.dto.CommentItem;
import com.ssafy.bidalarm.board.dto.CommentListResponse;
import com.ssafy.bidalarm.board.dto.CommentRow;
import com.ssafy.bidalarm.board.dto.PostAuthor;
import com.ssafy.bidalarm.board.mapper.CommentMapper;
import com.ssafy.bidalarm.board.mapper.PostMapper;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

/** 댓글 목록. FR-BOARD-04.1·04.2 */
@Service
public class CommentListService {

  private static final int PAGE_SIZE = 20;

  private final PostMapper postMapper;
  private final CommentMapper commentMapper;

  public CommentListService(PostMapper postMapper, CommentMapper commentMapper) {
    this.postMapper = postMapper;
    this.commentMapper = commentMapper;
  }

  /** viewer는 로그인하지 않았으면 null이다. 쿼리는 글 확인, 최상위, 답글, 수 두 번으로 많아야 다섯 번이다. */
  public CommentListResponse list(long postId, Integer pageParam, AuthMember viewer) {
    int page = pageParam == null ? 1 : pageParam;
    if (page < 1) {
      throw new BusinessException(ErrorCode.INVALID_INPUT);
    }
    if (postMapper.findById(postId) == null) {
      throw new BusinessException(ErrorCode.POST_NOT_FOUND);
    }
    List<CommentRow> tops =
        commentMapper.findTopLevel(postId, PAGE_SIZE, (long) (page - 1) * PAGE_SIZE);
    Map<Long, List<CommentItem>> repliesByParent = new HashMap<>();
    if (!tops.isEmpty()) {
      List<Long> parentIds = tops.stream().map(CommentRow::id).toList();
      for (CommentRow reply : commentMapper.findReplies(parentIds)) {
        repliesByParent
            .computeIfAbsent(reply.parentId(), k -> new ArrayList<>())
            .add(toItem(reply, viewer, null));
      }
    }
    List<CommentItem> items =
        tops.stream()
            .map(
                top ->
                    toItem(top, viewer, repliesByParent.getOrDefault(top.id(), new ArrayList<>())))
            .toList();
    return new CommentListResponse(
        items,
        page,
        PAGE_SIZE,
        commentMapper.countTopLevel(postId),
        commentMapper.countAlive(postId));
  }

  private CommentItem toItem(CommentRow row, AuthMember viewer, List<CommentItem> replies) {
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
