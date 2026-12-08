package com.ssafy.bidalarm.board.service;

import com.ssafy.bidalarm.board.dto.CommentCreateRequest;
import com.ssafy.bidalarm.board.dto.CommentInsert;
import com.ssafy.bidalarm.board.dto.CommentItem;
import com.ssafy.bidalarm.board.dto.CommentRow;
import com.ssafy.bidalarm.board.mapper.CommentMapper;
import com.ssafy.bidalarm.board.mapper.PostMapper;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.mapper.MemberMapper;
import com.ssafy.bidalarm.notification.service.CommentNotifier;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

/** 댓글 쓰기. FR-BOARD-04.3·04.4. 저장 뒤 새 댓글 알림을 부른다(FR-NOTI-01.5, 실패해도 댓글은 유지). */
@Service
public class CommentCreateService {

  private static final Logger log = LoggerFactory.getLogger(CommentCreateService.class);
  private static final ZoneId KST = ZoneId.of("Asia/Seoul");

  private final MemberMapper memberMapper;
  private final PostMapper postMapper;
  private final CommentMapper commentMapper;
  private final CommentInputValidator validator;
  private final Clock clock;
  private final CommentNotifier notifier;

  public CommentCreateService(
      MemberMapper memberMapper,
      PostMapper postMapper,
      CommentMapper commentMapper,
      CommentInputValidator validator,
      Clock clock,
      CommentNotifier notifier) {
    this.memberMapper = memberMapper;
    this.postMapper = postMapper;
    this.commentMapper = commentMapper;
    this.validator = validator;
    this.clock = clock;
    this.notifier = notifier;
  }

  public CommentItem create(long postId, AuthMember writer, CommentCreateRequest request) {
    if (memberMapper.findActiveInfoById(writer.memberId()) == null) {
      throw new BusinessException(ErrorCode.UNAUTHORIZED);
    }
    if (postMapper.findById(postId) == null) {
      throw new BusinessException(ErrorCode.POST_NOT_FOUND);
    }
    if (request == null) {
      throw new BusinessException(ErrorCode.INVALID_INPUT);
    }
    if (request.parentId() != null) {
      checkParent(postId, request.parentId());
    }
    validator.validate(request.content());
    LocalDateTime now = LocalDateTime.now(clock.withZone(KST)).truncatedTo(ChronoUnit.SECONDS);
    CommentInsert insert =
        new CommentInsert(postId, writer.memberId(), request.content(), request.parentId(), now);
    try {
      commentMapper.insert(insert);
    } catch (DataIntegrityViolationException e) {
      throw new BusinessException(ErrorCode.POST_NOT_FOUND);
    }
    CommentRow saved = commentMapper.findById(insert.getId());
    if (saved == null) {
      throw new BusinessException(ErrorCode.POST_NOT_FOUND);
    }
    try {
      notifier.notifyNewComment(postId, insert.getId(), writer.memberId());
    } catch (RuntimeException e) {
      log.warn(
          "새 댓글 알림 실패 {} postId={} commentId={}",
          e.getClass().getSimpleName(),
          postId,
          insert.getId());
    }
    return CommentItems.toItem(saved, writer, null);
  }

  private void checkParent(long postId, long parentId) {
    CommentRow parent = commentMapper.findById(parentId);
    if (parent == null || parent.deletedAt() != null) {
      throw new BusinessException(ErrorCode.COMMENT_NOT_FOUND);
    }
    if (parent.postId() != postId) {
      throw new BusinessException(ErrorCode.INVALID_INPUT);
    }
    if (parent.parentId() != null) {
      throw new BusinessException(ErrorCode.INVALID_INPUT, "답글에는 답글을 달 수 없어요");
    }
  }
}
