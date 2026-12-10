package com.ssafy.bidalarm.notification.service;

import com.ssafy.bidalarm.notification.dto.NewNotification;
import com.ssafy.bidalarm.notification.mapper.NotificationMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Component;

/** 알림 저장. FR-NOTI-01.1 (정한 것 1·15~18). */
@Component
public class NotificationWriter {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");

  private final NotificationMapper mapper;
  private final Clock clock;

  public NotificationWriter(NotificationMapper mapper, Clock clock) {
    this.mapper = mapper;
    this.clock = clock;
  }

  /** 새로 저장된 건수를 돌려준다. 목록 안 (회원, 종류, 대상)이 같은 건은 첫 건만 남긴다. CHECK·FK 위반은 그대로 던진다. */
  public int saveAll(List<NewNotification> list) {
    LocalDateTime now = LocalDateTime.now(clock.withZone(KST)).truncatedTo(ChronoUnit.SECONDS);
    Set<List<Object>> seen = new LinkedHashSet<>();
    int saved = 0;
    for (NewNotification n : list) {
      if (seen.add(List.of(n.memberId(), n.type(), n.targetKey()))) {
        saved += mapper.insertIfAbsent(n, now);
      }
    }
    return saved;
  }
}
