package com.ssafy.bidalarm.notification.service;

import com.ssafy.bidalarm.notification.mapper.AgencyNewBidMapper;
import java.time.Clock;
import org.springframework.stereotype.Component;

/** 기관 새 공고 알림 만들기. FR-FOLLOW-03.7 */
@Component
public class AgencyNewBidNotifier {

  private final AgencyNewBidMapper mapper;
  private final NotificationWriter writer;
  private final Clock clock;

  public AgencyNewBidNotifier(AgencyNewBidMapper mapper, NotificationWriter writer, Clock clock) {
    this.mapper = mapper;
    this.writer = writer;
    this.clock = clock;
  }

  /** 새로 저장된 알림 건수를 돌려준다. */
  public int run() {
    throw new UnsupportedOperationException("FR-FOLLOW-03.7 미구현");
  }
}
