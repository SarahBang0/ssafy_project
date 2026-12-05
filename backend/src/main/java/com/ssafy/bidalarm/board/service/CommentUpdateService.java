package com.ssafy.bidalarm.board.service;

import com.ssafy.bidalarm.board.dto.CommentItem;
import com.ssafy.bidalarm.board.dto.CommentRow;
import com.ssafy.bidalarm.board.dto.CommentUpdate;
import com.ssafy.bidalarm.board.dto.CommentUpdateRequest;
import com.ssafy.bidalarm.board.mapper.CommentMapper;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.mapper.MemberMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import org.springframework.stereotype.Service;

/** 댓글 고치기. FR-BOARD-04.5 */
@Service
public class CommentUpdateService {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");

  private final MemberMapper memberMapper;
  private final CommentMapper commentMapper;
  private final CommentInputValidator validator;
  private final Clock clock;

  public CommentUpdateService(
      MemberMapper memberMapper,
      CommentMapper commentMapper,
      CommentInputValidator validator,
      Clock clock) {
    this.memberMapper = memberMapper;
    this.commentMapper = commentMapper;
    this.validator = validator;
    this.clock = clock;
  }

  public CommentItem update(long commentId, AuthMember editor, CommentUpdateRequest request) {
    long memberId = editor.memberId();
    if (memberMapper.findActiveInfoById(memberId) == null) {
      throw new BusinessException(ErrorCode.UNAUTHORIZED);
    }
    CommentRow comment = commentMapper.findById(commentId);
    if (comment == null || comment.deletedAt() != null) {
      throw new BusinessException(ErrorCode.COMMENT_NOT_FOUND);
    }
    if (comment.memberId() == null || comment.memberId().longValue() != memberId) {
      throw new BusinessException(ErrorCode.FORBIDDEN, "내가 쓴 댓글만 고칠 수 있어요");
    }
    if (request == null) {
      throw new BusinessException(ErrorCode.INVALID_INPUT);
    }
    validator.validate(request.content());
    LocalDateTime now = LocalDateTime.now(clock.withZone(KST)).truncatedTo(ChronoUnit.SECONDS);
    int changed =
        commentMapper.update(new CommentUpdate(commentId, memberId, request.content(), now));
    if (changed == 0) {
      throw new BusinessException(ErrorCode.COMMENT_NOT_FOUND);
    }
    CommentRow saved = commentMapper.findById(commentId);
    if (saved == null || saved.deletedAt() != null) {
      throw new BusinessException(ErrorCode.COMMENT_NOT_FOUND);
    }
    return CommentItems.toItem(saved, editor, null);
  }
}
