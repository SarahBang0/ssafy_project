package com.ssafy.bidalarm.follow.service;

import com.ssafy.bidalarm.follow.dto.CompanyPostsResponse;
import com.ssafy.bidalarm.follow.mapper.FollowMapper;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import org.springframework.stereotype.Service;

/** 회사 작성 글. FR-FOLLOW-01.10 */
@Service
public class CompanyPostsService {

  private final FollowMapper followMapper;

  public CompanyPostsService(FollowMapper followMapper) {
    this.followMapper = followMapper;
  }

  /** 입력 400이 404보다 먼저다. */
  public CompanyPostsResponse list(long companyId, Integer page, Integer size) {
    PageParams params = PageParams.of(page, size);
    if (followMapper.findCardRow(companyId) == null || !followMapper.hasActiveMember(companyId)) {
      throw new BusinessException(ErrorCode.COMPANY_NOT_FOUND);
    }
    return new CompanyPostsResponse(
        followMapper.findCompanyPosts(companyId, params.size(), params.offset()),
        params.page(),
        params.size(),
        followMapper.countCompanyPosts(companyId));
  }
}
