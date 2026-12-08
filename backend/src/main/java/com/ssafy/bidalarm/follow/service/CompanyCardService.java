package com.ssafy.bidalarm.follow.service;

import com.ssafy.bidalarm.follow.dto.CompanyCard;
import com.ssafy.bidalarm.follow.dto.CompanyCardRow;
import com.ssafy.bidalarm.follow.mapper.FollowMapper;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.mapper.MemberMapper;
import org.springframework.stereotype.Service;

/** 회사 카드. FR-FOLLOW-01.9 */
@Service
public class CompanyCardService {

  private final FollowMapper followMapper;
  private final MemberMapper memberMapper;

  public CompanyCardService(FollowMapper followMapper, MemberMapper memberMapper) {
    this.followMapper = followMapper;
    this.memberMapper = memberMapper;
  }

  /** viewer는 로그인하지 않았으면 null이다. */
  public CompanyCard getCard(long companyId, AuthMember viewer) {
    CompanyCardRow row = followMapper.findCardRow(companyId);
    if (row == null || !followMapper.hasActiveMember(companyId)) {
      throw new BusinessException(ErrorCode.COMPANY_NOT_FOUND);
    }
    boolean following =
        viewer != null
            && memberMapper.findActiveInfoById(viewer.memberId()) != null
            && followMapper.exists(viewer.memberId(), companyId);
    return new CompanyCard(
        row.id(),
        row.name(),
        row.industry(),
        row.region(),
        row.scale(),
        row.directProduction(),
        followMapper.findLicenseNames(companyId),
        row.createdAt(),
        followMapper.countActiveFollowers(companyId),
        followMapper.countActiveFollowing(companyId),
        following);
  }
}
