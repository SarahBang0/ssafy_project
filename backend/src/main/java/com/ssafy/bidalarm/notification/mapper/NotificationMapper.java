package com.ssafy.bidalarm.notification.mapper;

import com.ssafy.bidalarm.notification.dto.NewNotification;
import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** notification 매퍼. FR-NOTI-01.1 */
@Mapper
public interface NotificationMapper {

  /** 같은 (회원, 종류, 대상)이 없으면 넣고 1, 있으면 0. */
  int insertIfAbsent(@Param("n") NewNotification n, @Param("now") LocalDateTime now);
}
