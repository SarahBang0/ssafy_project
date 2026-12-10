package com.ssafy.bidalarm.notification.mapper;

import com.ssafy.bidalarm.notification.dto.AgencyNewTarget;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 기관 새 공고 알림 대상 조회. FR-FOLLOW-03.7 */
@Mapper
public interface AgencyNewBidMapper {

  /** since 이상에 처음 수집된 공고 × 그 공고 최신 차수 수요기관을 팔로우한 ACTIVE 회원 (공고가 팔로우보다 늦은 쌍만). */
  List<AgencyNewTarget> findTargets(@Param("since") LocalDateTime since);
}
