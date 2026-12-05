package com.ssafy.bidalarm.follow.service;

import com.ssafy.bidalarm.follow.dto.FollowResult;
import com.ssafy.bidalarm.follow.dto.UnfollowResult;
import com.ssafy.bidalarm.follow.mapper.FollowMapper;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.dto.MemberInfo;
import com.ssafy.bidalarm.member.mapper.MemberMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

/** 회사 팔로우. FR-FOLLOW-01.2 */
@Service
public class FollowService {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");

  private final MemberMapper memberMapper;
  private final FollowMapper followMapper;
  private final Clock clock;

  public FollowService(MemberMapper memberMapper, FollowMapper followMapper, Clock clock) {
    this.memberMapper = memberMapper;
    this.followMapper = followMapper;
    this.clock = clock;
  }

  // @Transactional을 붙이지 않는다: 넣기가 바로 커밋돼야 뒤에서 세는 팔로워 수에 동시에 들어온 다른 요청의 행까지 잡힌다.
  // 트랜잭션 안이면 MySQL(REPEATABLE READ)에서 늦은 요청의 followerCount가 하나 적을 수 있다 (#753 리뷰).
  public FollowResult follow(long companyId, AuthMember member) {
    long memberId = member.memberId();
    MemberInfo me = memberMapper.findActiveInfoById(memberId);
    if (me == null) {
      throw new BusinessException(ErrorCode.UNAUTHORIZED);
    }
    if (me.companyId() == companyId) {
      throw new BusinessException(ErrorCode.CANNOT_FOLLOW_OWN_COMPANY);
    }
    if (followMapper.exists(memberId, companyId)) {
      return new FollowResult(true, true, followMapper.countActiveFollowers(companyId));
    }
    if (!followMapper.hasActiveMember(companyId)) {
      throw new BusinessException(ErrorCode.COMPANY_NOT_FOUND);
    }
    LocalDateTime now = LocalDateTime.now(clock.withZone(KST)).truncatedTo(ChronoUnit.SECONDS);
    boolean already = false;
    try {
      followMapper.insert(memberId, companyId, now);
    } catch (DuplicateKeyException e) {
      already = true;
    }
    return new FollowResult(true, already, followMapper.countActiveFollowers(companyId));
  }

  public UnfollowResult unfollow(long companyId, AuthMember member) {
    long memberId = member.memberId();
    if (memberMapper.findActiveInfoById(memberId) == null) {
      throw new BusinessException(ErrorCode.UNAUTHORIZED);
    }
    followMapper.delete(memberId, companyId);
    return new UnfollowResult(false, followMapper.countActiveFollowers(companyId));
  }
}
