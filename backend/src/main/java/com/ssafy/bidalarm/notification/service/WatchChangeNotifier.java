package com.ssafy.bidalarm.notification.service;

import com.ssafy.bidalarm.notification.mapper.WatchChangeMapper;
import org.springframework.stereotype.Component;

/** 찜한 공고 변경·취소 알림 만들기. FR-NOTI-01.4 */
@Component
public class WatchChangeNotifier {

  private final WatchChangeMapper mapper;
  private final NotificationWriter writer;

  public WatchChangeNotifier(WatchChangeMapper mapper, NotificationWriter writer) {
    this.mapper = mapper;
    this.writer = writer;
  }

  /** 새로 저장된 알림 건수를 돌려준다. */
  public int run() {
    throw new UnsupportedOperationException("FR-NOTI-01.4 미구현");
  }
}
