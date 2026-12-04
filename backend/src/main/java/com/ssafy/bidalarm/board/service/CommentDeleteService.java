package com.ssafy.bidalarm.board.service;

import com.ssafy.bidalarm.board.dto.CommentRow;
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

/** 댓글 지우기. FR-BOARD-04.6 */
@Service
public class CommentDeleteService {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");

  private final MemberMapper memberMapper;
  private final CommentMapper commentMapper;
  private final Clock clock;

  public CommentDeleteService(MemberMapper memberMapper, CommentMapper commentMapper, Clock clock) {
    this.memberMapper = memberMapper;
    this.commentMapper = commentMapper;
    this.clock = clock;
  }

  public void delete(long commentId, AuthMember member) {
    long memberId = member.memberId();
    if (memberMapper.findActiveInfoById(memberId) == null) {
      throw new BusinessException(ErrorCode.UNAUTHORIZED);
    }
    CommentRow comment = commentMapper.findById(commentId);
    if (comment == null || comment.deletedAt() != null) {
      throw new BusinessException(ErrorCode.COMMENT_NOT_FOUND);
    }
    if (comment.memberId() == null || comment.memberId().longValue() != memberId) {
      throw new BusinessException(ErrorCode.FORBIDDEN, "내가 쓴 댓글만 지울 수 있어요");
    }
    LocalDateTime now = LocalDateTime.now(clock.withZone(KST)).truncatedTo(ChronoUnit.SECONDS);
    if (commentMapper.softDelete(commentId, memberId, now) == 0) {
      throw new BusinessException(ErrorCode.COMMENT_NOT_FOUND);
    }
  }
}
