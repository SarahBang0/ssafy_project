package com.ssafy.bidalarm.follow.service;

import com.ssafy.bidalarm.follow.dto.CompanyFollowersResponse;
import com.ssafy.bidalarm.follow.mapper.FollowMapper;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.mapper.MemberMapper;
import org.springframework.stereotype.Service;

/** 회사 팔로워 목록. FR-FOLLOW-01.12 */
@Service
public class CompanyFollowersService {

  private final FollowMapper followMapper;
  private final MemberMapper memberMapper;

  public CompanyFollowersService(FollowMapper followMapper, MemberMapper memberMapper) {
    this.followMapper = followMapper;
    this.memberMapper = memberMapper;
  }

  /** 입력 400(page·size·sort)이 404보다 먼저다. viewer는 비로그인이면 null. */
  public CompanyFollowersResponse list(
      long companyId, Integer page, Integer size, String sort, AuthMember viewer) {
    PageParams params = PageParams.of(page, size);
    FollowSort followSort = FollowSort.of(sort);
    if (followMapper.findCardRow(companyId) == null || !followMapper.hasActiveMember(companyId)) {
      throw new BusinessException(ErrorCode.COMPANY_NOT_FOUND);
    }
    Long viewerMemberId =
        viewer != null && memberMapper.findActiveInfoById(viewer.memberId()) != null
            ? viewer.memberId()
            : null;
    return new CompanyFollowersResponse(
        followMapper.findCompanyFollowers(
            companyId, viewerMemberId, followSort.name(), params.size(), params.offset()),
        params.page(),
        params.size(),
        followMapper.countActiveFollowers(companyId));
  }
}
