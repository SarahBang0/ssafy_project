package com.ssafy.bidalarm.follow.service;

import com.ssafy.bidalarm.agency.mapper.AgencyMapper;
import com.ssafy.bidalarm.follow.dto.AgencyFollowResult;
import com.ssafy.bidalarm.follow.dto.AgencyUnfollowResult;
import com.ssafy.bidalarm.follow.mapper.AgencyFollowMapper;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.mapper.MemberMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

/** 기관 팔로우. FR-FOLLOW-03.2·03.3 */
@Service
public class AgencyFollowService {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");

  private final MemberMapper memberMapper;
  private final AgencyMapper agencyMapper;
  private final AgencyFollowMapper agencyFollowMapper;
  private final Clock clock;

  public AgencyFollowService(
      MemberMapper memberMapper,
      AgencyMapper agencyMapper,
      AgencyFollowMapper agencyFollowMapper,
      Clock clock) {
    this.memberMapper = memberMapper;
    this.agencyMapper = agencyMapper;
    this.agencyFollowMapper = agencyFollowMapper;
    this.clock = clock;
  }

  // @Transactional을 붙이지 않는다: 중복 키 예외가 트랜잭션을 롤백 전용으로 만들지 않게 (회사 팔로우와 같은 방식).
  public AgencyFollowResult follow(String agencyCode, AuthMember member) {
    long memberId = member.memberId();
    if (memberMapper.findActiveInfoById(memberId) == null) {
      throw new BusinessException(ErrorCode.UNAUTHORIZED);
    }
    long agencyId =
        agencyMapper
            .findIdByCode(agencyCode)
            .orElseThrow(() -> new BusinessException(ErrorCode.AGENCY_NOT_FOUND));
    if (agencyFollowMapper.exists(memberId, agencyId)) {
      return new AgencyFollowResult(true, true);
    }
    LocalDateTime now = LocalDateTime.now(clock.withZone(KST)).truncatedTo(ChronoUnit.SECONDS);
    boolean already = false;
    try {
      agencyFollowMapper.insert(memberId, agencyId, now);
    } catch (DuplicateKeyException e) {
      already = true;
    }
    return new AgencyFollowResult(true, already);
  }

  public AgencyUnfollowResult unfollow(String agencyCode, AuthMember member) {
    long memberId = member.memberId();
    if (memberMapper.findActiveInfoById(memberId) == null) {
      throw new BusinessException(ErrorCode.UNAUTHORIZED);
    }
    agencyMapper
        .findIdByCode(agencyCode)
        .ifPresent(agencyId -> agencyFollowMapper.delete(memberId, agencyId));
    return new AgencyUnfollowResult(false);
  }
}
