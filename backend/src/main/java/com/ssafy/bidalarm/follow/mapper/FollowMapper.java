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

  int countActiveFollowers(@Param("companyId") long companyId);

  int countActiveFollowing(@Param("companyId") long companyId);

  boolean hasActiveMember(@Param("companyId") long companyId);
}
