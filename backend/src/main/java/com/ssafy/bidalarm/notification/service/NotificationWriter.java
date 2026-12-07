package com.ssafy.bidalarm.notification.service;

import com.ssafy.bidalarm.notification.dto.NewNotification;
import com.ssafy.bidalarm.notification.mapper.NotificationMapper;
import java.time.Clock;
import java.util.List;
import org.springframework.stereotype.Component;

/** 알림 저장. FR-NOTI-01.1 */
@Component
public class NotificationWriter {

  public NotificationWriter(NotificationMapper mapper, Clock clock) {}

  /** 새로 저장된 건수를 돌려준다. */
  public int saveAll(List<NewNotification> list) {
    throw new UnsupportedOperationException("FR-NOTI-01.1 미구현");
  }
}
