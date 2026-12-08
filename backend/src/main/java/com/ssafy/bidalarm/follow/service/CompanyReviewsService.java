package com.ssafy.bidalarm.follow.service;

import com.ssafy.bidalarm.agency.service.ReviewSummaryLine;
import com.ssafy.bidalarm.follow.dto.CompanyReviewItem;
import com.ssafy.bidalarm.follow.dto.CompanyReviewsResponse;
import com.ssafy.bidalarm.follow.mapper.FollowMapper;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import org.springframework.stereotype.Service;

/** 회사 작성 리뷰. FR-FOLLOW-01.11 */
@Service
public class CompanyReviewsService {

  private final FollowMapper followMapper;

  public CompanyReviewsService(FollowMapper followMapper) {
    this.followMapper = followMapper;
  }

  /** 입력 400이 404보다 먼저다. */
  public CompanyReviewsResponse list(long companyId, Integer page, Integer size) {
    PageParams params = PageParams.of(page, size);
    if (followMapper.findCardRow(companyId) == null || !followMapper.hasActiveMember(companyId)) {
      throw new BusinessException(ErrorCode.COMPANY_NOT_FOUND);
    }
    return new CompanyReviewsResponse(
        followMapper.findCompanyReviews(companyId, params.size(), params.offset()).stream()
            .map(
                r ->
                    new CompanyReviewItem(
                        r.reviewId(),
                        r.agencyCode(),
                        r.agencyName(),
                        r.ratingChange(),
                        r.ratingPayment(),
                        r.ratingCommunication(),
                        ReviewSummaryLine.of(r.content()),
                        r.createdAt()))
            .toList(),
        params.page(),
        params.size(),
        followMapper.countCompanyReviews(companyId));
  }
}
