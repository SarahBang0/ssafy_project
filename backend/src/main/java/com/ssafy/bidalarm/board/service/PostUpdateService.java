package com.ssafy.bidalarm.board.service;

import com.ssafy.bidalarm.board.dto.PostCreateRequest;
import com.ssafy.bidalarm.board.dto.PostDetail;
import com.ssafy.bidalarm.board.dto.PostRow;
import com.ssafy.bidalarm.board.dto.PostUpdate;
import com.ssafy.bidalarm.board.mapper.PostMapper;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.mapper.MemberMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import org.springframework.stereotype.Service;

/** 글 고치기. FR-BOARD-01.3 */
@Service
public class PostUpdateService {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");

  private final MemberMapper memberMapper;
  private final PostMapper postMapper;
  private final PostInputValidator validator;
  private final PostDetailService postDetailService;
  private final PostBidTagResolver bidTagResolver;
  private final Clock clock;

  public PostUpdateService(
      MemberMapper memberMapper,
      PostMapper postMapper,
      PostInputValidator validator,
      PostDetailService postDetailService,
      PostBidTagResolver bidTagResolver,
      Clock clock) {
    this.memberMapper = memberMapper;
    this.postMapper = postMapper;
    this.validator = validator;
    this.postDetailService = postDetailService;
    this.bidTagResolver = bidTagResolver;
    this.clock = clock;
  }

  public PostDetail update(long postId, AuthMember editor, PostCreateRequest request) {
    long memberId = editor.memberId();
    if (memberMapper.findActiveInfoById(memberId) == null) {
      throw new BusinessException(ErrorCode.UNAUTHORIZED);
    }
    PostRow post = postMapper.findById(postId);
    if (post == null) {
      throw new BusinessException(ErrorCode.POST_NOT_FOUND);
    }
    if (post.memberId() == null || post.memberId().longValue() != memberId) {
      throw new BusinessException(ErrorCode.FORBIDDEN, "내가 쓴 글만 고칠 수 있어요");
    }
    if (request == null) {
      throw new BusinessException(ErrorCode.INVALID_INPUT);
    }
    String title = validator.validate(request);
    String bidNo = bidTagResolver.resolve(request.bidNo());
    LocalDateTime now = LocalDateTime.now(clock.withZone(KST)).truncatedTo(ChronoUnit.SECONDS);
    int changed =
        postMapper.update(
            new PostUpdate(
                postId, memberId, request.category(), title, request.content(), bidNo, now));
    if (changed == 0) {
      throw new BusinessException(ErrorCode.POST_NOT_FOUND);
    }
    return postDetailService.getDetail(postId, editor);
  }
}
