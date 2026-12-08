package com.ssafy.bidalarm.notification.service;

import com.ssafy.bidalarm.notification.mapper.PreSpecBidOpenedMapper;
import java.time.Clock;
import org.springframework.stereotype.Component;

/** 찜한 사전규격의 본공고 공개 알림 만들기. FR-NOTI-01.2 (정한 것 5·11·13·14·15) */
@Component
public class PreSpecBidOpenedNotifier {

  private final PreSpecBidOpenedMapper mapper;
  private final NotificationWriter writer;
  private final Clock clock;

  public PreSpecBidOpenedNotifier(
      PreSpecBidOpenedMapper mapper, NotificationWriter writer, Clock clock) {
    this.mapper = mapper;
    this.writer = writer;
    this.clock = clock;
  }

  /** 새로 저장된 알림 건수를 돌려준다. */
  public int run() {
    return writer.saveAll(mapper.findOpenedTargets());
  }
}
