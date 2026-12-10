package com.ssafy.bidalarm.notification.mapper;

import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 끈 알림 종류 저장. FR-NOTI-04.1 */
@Mapper
public interface NotificationMuteMapper {

  /** 종류를 끈다. 이미 꺼져 있으면 오류 없이 행 1개를 유지한다. */
  int mute(
      @Param("memberId") long memberId,
      @Param("type") String type,
      @Param("now") LocalDateTime now);

  /** 종류를 다시 켠다. 끈 행이 없어도 오류 없이 0을 돌려준다. */
  int unmute(@Param("memberId") long memberId, @Param("type") String type);

  /** 회원이 끈 종류 목록. */
  List<String> findMutedTypes(@Param("memberId") long memberId);
}
