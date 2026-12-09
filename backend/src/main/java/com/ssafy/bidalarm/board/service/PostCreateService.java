package com.ssafy.bidalarm.board.service;

import com.ssafy.bidalarm.board.dto.PostCreateRequest;
import com.ssafy.bidalarm.board.dto.PostDetail;
import com.ssafy.bidalarm.board.dto.PostInsert;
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

/** 글 쓰기. FR-BOARD-01.2 */
@Service
public class PostCreateService {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");

  private final MemberMapper memberMapper;
  private final PostMapper postMapper;
  private final PostInputValidator validator;
  private final PostDetailService postDetailService;
  private final PostBidTagResolver bidTagResolver;
  private final Clock clock;

  public PostCreateService(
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

  public PostDetail create(AuthMember writer, PostCreateRequest request) {
    if (memberMapper.findActiveInfoById(writer.memberId()) == null) {
      throw new BusinessException(ErrorCode.UNAUTHORIZED);
    }
    if (request == null) {
      throw new BusinessException(ErrorCode.INVALID_INPUT);
    }
    String title = validator.validate(request);
    String bidNo = bidTagResolver.resolve(request.bidNo());
    LocalDateTime now = LocalDateTime.now(clock.withZone(KST)).truncatedTo(ChronoUnit.SECONDS);
    PostInsert insert =
        new PostInsert(writer.memberId(), request.category(), title, request.content(), bidNo, now);
    postMapper.insert(insert);
    return postDetailService.getDetail(insert.getId(), writer);
  }
}
