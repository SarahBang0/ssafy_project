package com.ssafy.bidalarm.notification.scheduler;

import com.ssafy.bidalarm.notification.service.MatchNewBidNotifier;
import com.ssafy.bidalarm.notification.service.PreSpecBidOpenedNotifier;
import com.ssafy.bidalarm.notification.service.WatchChangeNotifier;
import com.ssafy.bidalarm.notification.service.WatchDeadlineNotifier;

/** 알림 4종을 2시간마다 실행한다 (FR-NOTI-01.7). 빈 껍데기. */
public class NotificationScheduler {

  public NotificationScheduler(
      PreSpecBidOpenedNotifier preSpecBidOpenedNotifier,
      WatchDeadlineNotifier watchDeadlineNotifier,
      WatchChangeNotifier watchChangeNotifier,
      MatchNewBidNotifier matchNewBidNotifier) {}

  public void run() {}
}
