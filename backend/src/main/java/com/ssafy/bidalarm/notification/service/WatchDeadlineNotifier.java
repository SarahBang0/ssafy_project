package com.ssafy.bidalarm.notification.service;

import com.ssafy.bidalarm.notification.mapper.WatchDeadlineMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import org.springframework.stereotype.Component;

/**
 * 찜한 공고 마감 D-3 알림 만들기. FR-NOTI-01.3 (정한 것 2·6·13·14).
 *
 * <p>오늘(KST)부터 3일 뒤 날짜 끝까지 마감이고 아직 마감 전인 공고를 알린다. 다시 보내지 않음은 UK(대상 = 공고번호)가 맡는다.
 */
@Component
public class WatchDeadlineNotifier {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");

  private final WatchDeadlineMapper mapper;
  private final NotificationWriter writer;
  private final Clock clock;

  public WatchDeadlineNotifier(WatchDeadlineMapper mapper, NotificationWriter writer, Clock clock) {
    this.mapper = mapper;
    this.writer = writer;
    this.clock = clock;
  }

  /** 새로 저장된 알림 건수를 돌려준다. */
  public int run() {
    LocalDateTime now = LocalDateTime.now(clock.withZone(KST)).truncatedTo(ChronoUnit.SECONDS);
    LocalDateTime limit = now.toLocalDate().plusDays(4).atStartOfDay();
    return writer.saveAll(mapper.findDeadlineTargets(now, limit));
  }
}
