package com.ssafy.bidalarm.notification.mapper;

import com.ssafy.bidalarm.notification.dto.NewNotification;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;

/** 찜 공고 변경·취소 알림 대상 조회. FR-NOTI-01.4 */
@Mapper
public interface WatchChangeMapper {

  /** 찜 이후 생긴 변경 행이 있는 (찜 공고, 뒤 차수)마다 ACTIVE 회원별 알림 후보. */
  List<NewNotification> findChangeTargets();

  /** 찜 이후 등록된 CANCELED 최신 차수마다 ACTIVE 회원별 알림 후보. */
  List<NewNotification> findCancelTargets();
}
