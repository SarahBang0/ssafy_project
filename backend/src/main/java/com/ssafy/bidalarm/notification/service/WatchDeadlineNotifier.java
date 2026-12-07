package com.ssafy.bidalarm.notification.service;

import com.ssafy.bidalarm.notification.mapper.WatchDeadlineMapper;
import java.time.Clock;
import org.springframework.stereotype.Component;

/** 찜한 공고 마감 D-3 알림 만들기. FR-NOTI-01.3 */
@Component
public class WatchDeadlineNotifier {

  public WatchDeadlineNotifier(
      WatchDeadlineMapper mapper, NotificationWriter writer, Clock clock) {}

  /** 새로 저장된 알림 건수를 돌려준다. */
  public int run() {
    throw new UnsupportedOperationException("FR-NOTI-01.3 미구현");
  }
}
