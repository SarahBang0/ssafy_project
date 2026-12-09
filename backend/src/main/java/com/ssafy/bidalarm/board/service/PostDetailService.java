package com.ssafy.bidalarm.board.service;

import com.ssafy.bidalarm.board.dto.PostAuthor;
import com.ssafy.bidalarm.board.dto.PostBidCard;
import com.ssafy.bidalarm.board.dto.PostDetail;
import com.ssafy.bidalarm.board.dto.PostRow;
import com.ssafy.bidalarm.board.mapper.PostMapper;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import org.springframework.stereotype.Service;

/** 글 보기. FR-BOARD-01.1 */
@Service
public class PostDetailService {

  private final PostMapper postMapper;

  public PostDetailService(PostMapper postMapper) {
    this.postMapper = postMapper;
  }

  /** viewer는 로그인하지 않았으면 null이다. */
  public PostDetail getDetail(long postId, AuthMember viewer) {
    PostRow row = postMapper.findById(postId);
    if (row == null) {
      throw new BusinessException(ErrorCode.POST_NOT_FOUND);
    }
    PostAuthor author = PostAuthor.of(row.memberStatus(), row.companyId(), row.companyName());
    boolean mine = !author.withdrawn() && viewer != null && viewer.memberId() == row.memberId();
    return new PostDetail(
        row.id(),
        row.category(),
        row.title(),
        row.content(),
        author,
        mine,
        card(row),
        row.createdAt(),
        row.updatedAt());
  }

  private static PostBidCard card(PostRow row) {
    if (row.bidNoticeNo() == null) {
      return null;
    }
    return new PostBidCard(
        row.bidNoticeNo(),
        row.bidTitle(),
        row.bidDemandAgencyName(),
        row.bidEstimatedPrice(),
        row.bidBudgetAmount(),
        row.bidCloseAt(),
        row.bidStatus());
  }
}
