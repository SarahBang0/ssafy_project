package com.ssafy.bidalarm.notification.mapper;

import com.ssafy.bidalarm.notification.dto.NewNotification;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 찜 마감 D-3 대상 조회. FR-NOTI-01.3 */
@Mapper
public interface WatchDeadlineMapper {

  /** now 초과 limit 미만 마감인 찜 공고의 ACTIVE 회원별 알림 후보. */
  List<NewNotification> findDeadlineTargets(
      @Param("now") LocalDateTime now, @Param("limit") LocalDateTime limit);
}
