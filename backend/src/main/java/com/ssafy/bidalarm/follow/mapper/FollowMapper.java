package com.ssafy.bidalarm.follow.mapper;

import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 회사 팔로우 저장·조회. FR-FOLLOW-01.1 */
@Mapper
public interface FollowMapper {

  int insert(
      @Param("memberId") long memberId,
      @Param("companyId") long companyId,
      @Param("createdAt") LocalDateTime createdAt);

  int delete(@Param("memberId") long memberId, @Param("companyId") long companyId);

  boolean exists(@Param("memberId") long memberId, @Param("companyId") long companyId);

  /** 이 회사를 팔로우한 ACTIVE 회원들이 속한 서로 다른 회사 수 (FR-FOLLOW-01.8). */
  int countActiveFollowers(@Param("companyId") long companyId);

  /** 이 회사의 ACTIVE 회원들이 팔로우한 서로 다른 회사 수 (FR-FOLLOW-01.8). */
  int countActiveFollowing(@Param("companyId") long companyId);

  boolean hasActiveMember(@Param("companyId") long companyId);
}
