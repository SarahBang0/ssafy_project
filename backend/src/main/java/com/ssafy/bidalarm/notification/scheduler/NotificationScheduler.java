package com.ssafy.bidalarm.notification.scheduler;

import com.ssafy.bidalarm.notification.service.AgencyNewBidNotifier;
import com.ssafy.bidalarm.notification.service.MatchNewBidNotifier;
import com.ssafy.bidalarm.notification.service.PreSpecBidOpenedNotifier;
import com.ssafy.bidalarm.notification.service.WatchChangeNotifier;
import com.ssafy.bidalarm.notification.service.WatchDeadlineNotifier;
import java.util.function.IntSupplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 알림 5종을 2시간마다 실행한다 (FR-NOTI-01.7, FR-FOLLOW-03.8). */
@Component
@ConditionalOnProperty(name = "collect.schedule.enabled", havingValue = "true")
public class NotificationScheduler {

  private static final Logger log = LoggerFactory.getLogger(NotificationScheduler.class);

  private final PreSpecBidOpenedNotifier preSpecBidOpenedNotifier;
  private final WatchDeadlineNotifier watchDeadlineNotifier;
  private final WatchChangeNotifier watchChangeNotifier;
  private final MatchNewBidNotifier matchNewBidNotifier;
  private final AgencyNewBidNotifier agencyNewBidNotifier;

  public NotificationScheduler(
      PreSpecBidOpenedNotifier preSpecBidOpenedNotifier,
      WatchDeadlineNotifier watchDeadlineNotifier,
      WatchChangeNotifier watchChangeNotifier,
      MatchNewBidNotifier matchNewBidNotifier,
      AgencyNewBidNotifier agencyNewBidNotifier) {
    this.preSpecBidOpenedNotifier = preSpecBidOpenedNotifier;
    this.watchDeadlineNotifier = watchDeadlineNotifier;
    this.watchChangeNotifier = watchChangeNotifier;
    this.matchNewBidNotifier = matchNewBidNotifier;
    this.agencyNewBidNotifier = agencyNewBidNotifier;
  }

  @Scheduled(cron = "0 40 0/2 * * *", zone = "Asia/Seoul")
  public void run() {
    String opened = runOne("연결", preSpecBidOpenedNotifier::run);
    String deadline = runOne("마감", watchDeadlineNotifier::run);
    String change = runOne("변경·취소", watchChangeNotifier::run);
    String match = runOne("맞춤", matchNewBidNotifier::run);
    String agency = runOne("기관", agencyNewBidNotifier::run);
    log.info(
        "알림 실행 결과: 연결 {} · 마감 {} · 변경·취소 {} · 맞춤 {} · 기관 {}",
        opened,
        deadline,
        change,
        match,
        agency);
  }

  private String runOne(String name, IntSupplier notifier) {
    try {
      return String.valueOf(notifier.getAsInt());
    } catch (RuntimeException e) {
      log.warn("{} 알림 실패, 다음 회차에 다시 시도: {}", name, e.toString());
      return "실패";
    }
  }
}
