package com.ssafy.bidalarm.board.service;

import com.ssafy.bidalarm.agency.service.ReviewSummaryLine;
import com.ssafy.bidalarm.board.dto.MyCommentItem;
import com.ssafy.bidalarm.board.dto.MyCommentListResponse;
import com.ssafy.bidalarm.board.mapper.CommentMapper;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.mapper.MemberMapper;
import java.util.List;
import org.springframework.stereotype.Service;

/** 내가 쓴 댓글 목록. FR-MYPAGE-02.2 */
@Service
public class MyCommentsService {

  private final MemberMapper memberMapper;
  private final CommentMapper commentMapper;

  public MyCommentsService(MemberMapper memberMapper, CommentMapper commentMapper) {
    this.memberMapper = memberMapper;
    this.commentMapper = commentMapper;
  }

  public MyCommentListResponse list(AuthMember member, Integer pageParam, Integer sizeParam) {
    long memberId = member.memberId();
    if (memberMapper.findActiveInfoById(memberId) == null) {
      throw new BusinessException(ErrorCode.UNAUTHORIZED);
    }
    int[] pageAndSize = PostListService.checkPageAndSize(pageParam, sizeParam);
    int page = pageAndSize[0];
    int size = pageAndSize[1];
    long offset = (long) (page - 1) * size;
    List<MyCommentItem> items =
        commentMapper.findMine(memberId, size, offset).stream()
            .map(
                r ->
                    new MyCommentItem(
                        r.id(),
                        r.postId(),
                        r.postTitle(),
                        ReviewSummaryLine.of(r.content()),
                        r.createdAt(),
                        r.updatedAt()))
            .toList();
    return new MyCommentListResponse(items, page, size, commentMapper.countMine(memberId));
  }
}
