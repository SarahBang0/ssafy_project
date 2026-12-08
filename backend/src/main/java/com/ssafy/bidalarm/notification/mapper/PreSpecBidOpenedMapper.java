package com.ssafy.bidalarm.notification.mapper;

import com.ssafy.bidalarm.notification.dto.NewNotification;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;

/** 찜한 사전규격의 본공고 공개 알림 대상 조회. FR-NOTI-01.2 */
@Mapper
public interface PreSpecBidOpenedMapper {

  /** 찜 이후 본공고(000차)가 공개된 연결 찜 행의 ACTIVE 회원별 알림 후보. */
  List<NewNotification> findOpenedTargets();
}
