package com.ssafy.bidalarm.notification.mapper;

import com.ssafy.bidalarm.notification.dto.NewNotification;
import com.ssafy.bidalarm.notification.dto.NotificationItem;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** notification 매퍼. FR-NOTI-01.1 */
@Mapper
public interface NotificationMapper {

  /** 같은 (회원, 종류, 대상)이 없으면 넣고 1, 있으면 0. */
  int insertIfAbsent(@Param("n") NewNotification n, @Param("now") LocalDateTime now);

  /** FR-NOTI-02.1 내 알림 한 쪽 (최신순, 같은 시각이면 id 내림차순). */
  List<NotificationItem> findPage(
      @Param("memberId") long memberId,
      @Param("types") List<String> types,
      @Param("size") int size,
      @Param("offset") long offset);

  /** FR-NOTI-02.1 내 알림 전체 건수. */
  long count(@Param("memberId") long memberId, @Param("types") List<String> types);

  /** FR-NOTI-02.2 안 읽은 알림 수. */
  long countUnread(@Param("memberId") long memberId);

  /** FR-BID-01.22 안 읽은 알림 중 종류 하나의 수. */
  long countUnreadByType(@Param("memberId") long memberId, @Param("type") String type);

  /** FR-NOTI-02.3 내 안 읽은 알림 한 건을 읽음으로. 바뀐 행 수(0 또는 1). */
  int markRead(
      @Param("id") long id, @Param("memberId") long memberId, @Param("now") LocalDateTime now);

  /** FR-NOTI-02.4 내 안 읽은 알림을 모두 읽음으로. 바뀐 행 수. */
  int markAllRead(@Param("memberId") long memberId, @Param("now") LocalDateTime now);

  /** FR-NOTI-02.3 내 알림이 있는지. */
  boolean existsByIdAndMember(@Param("id") long id, @Param("memberId") long memberId);
}
