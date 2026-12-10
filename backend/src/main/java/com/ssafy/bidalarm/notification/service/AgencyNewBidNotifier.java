package com.ssafy.bidalarm.notification.service;

import com.ssafy.bidalarm.notification.dto.AgencyNewTarget;
import com.ssafy.bidalarm.notification.dto.NewNotification;
import com.ssafy.bidalarm.notification.mapper.AgencyNewBidMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

/** 기관 새 공고 알림 만들기. FR-FOLLOW-03.7 */
@Component
public class AgencyNewBidNotifier {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");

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
    LocalDateTime now = LocalDateTime.now(clock.withZone(KST)).truncatedTo(ChronoUnit.SECONDS);
    List<NewNotification> notifications = new ArrayList<>();
    for (AgencyNewTarget t : mapper.findTargets(now.minusHours(4))) {
      notifications.add(new NewNotification(t.memberId(), "AGENCY_NEW", t.bidNo(), t.bidNo()));
    }
    return writer.saveAll(notifications);
  }
}
