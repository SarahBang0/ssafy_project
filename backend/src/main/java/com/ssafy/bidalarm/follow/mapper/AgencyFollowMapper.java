package com.ssafy.bidalarm.follow.mapper;

import com.ssafy.bidalarm.follow.dto.FollowingAgencyItem;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 기관 팔로우 저장·조회. FR-FOLLOW-03.1 */
@Mapper
public interface AgencyFollowMapper {

  int insert(
      @Param("memberId") long memberId,
      @Param("agencyId") long agencyId,
      @Param("createdAt") LocalDateTime createdAt);

  int delete(@Param("memberId") long memberId, @Param("agencyId") long agencyId);

  boolean exists(@Param("memberId") long memberId, @Param("agencyId") long agencyId);

  /** 내가 팔로우한 기관 줄. 팔로우 시각 내림차순, 같으면 id 내림차순. */
  List<FollowingAgencyItem> findMyFollowing(
      @Param("memberId") long memberId, @Param("limit") int limit, @Param("offset") long offset);

  long countMyFollowing(@Param("memberId") long memberId);
}
