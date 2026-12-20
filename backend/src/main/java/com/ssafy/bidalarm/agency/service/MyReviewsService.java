package com.ssafy.bidalarm.agency.service;

import com.ssafy.bidalarm.agency.dto.ReviewListResponse;
import com.ssafy.bidalarm.board.service.PostListService;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.mapper.MemberMapper;
import org.springframework.stereotype.Service;

/** 내가 쓴 기관 리뷰 목록. FR-MYPAGE-02.3 */
@Service
public class MyReviewsService {

  private final MemberMapper memberMapper;
  private final AgencyReviewService agencyReviewService;

  public MyReviewsService(MemberMapper memberMapper, AgencyReviewService agencyReviewService) {
    this.memberMapper = memberMapper;
    this.agencyReviewService = agencyReviewService;
  }

  public ReviewListResponse list(AuthMember member, Integer page, Integer size) {
    if (memberMapper.findActiveInfoById(member.memberId()) == null) {
      throw new BusinessException(ErrorCode.UNAUTHORIZED);
    }
    int[] pageAndSize = PostListService.checkPageAndSize(page, size);
    return agencyReviewService.listMine(member, pageAndSize[0], pageAndSize[1]);
  }
}
