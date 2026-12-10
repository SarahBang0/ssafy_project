package com.ssafy.bidalarm.notification;

/** 알림 종류. FR-NOTI-04.3 (껍데기) */
public enum NotificationType {
  PRE_SPEC_BID_OPENED,
  WATCH_DEADLINE,
  WATCH_CHANGED,
  WATCH_CANCELED,
  COMMENT_NEW,
  MATCH_NEW;

  public String group() {
    throw new UnsupportedOperationException();
  }
}
