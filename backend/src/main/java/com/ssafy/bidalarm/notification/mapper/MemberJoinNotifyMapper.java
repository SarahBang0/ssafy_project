package com.ssafy.bidalarm.notification.mapper;

import com.ssafy.bidalarm.notification.dto.NewNotification;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 합류 알림 대상 조회. FR-USER-07.21 */
@Mapper
public interface MemberJoinNotifyMapper {

  /** 그 회사 ACTIVE 대표 중 MEMBER_JOINED를 끄지 않은 사람에게 보낼 알림. */
  List<NewNotification> findTargets(
      @Param("companyId") long companyId, @Param("newMemberId") long newMemberId);
}
