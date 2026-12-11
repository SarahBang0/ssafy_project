package com.ssafy.bidalarm.notification;

/**
 * 알림 종류 원본 (FR-NOTI-04 정한 것 1번). 종류를 더하면 schema.sql의 notification·notification_mute CHECK 두 곳도 함께
 * 고친다.
 */
public enum NotificationType {
  PRE_SPEC_BID_OPENED("BID"),
  WATCH_DEADLINE("BID"),
  WATCH_CHANGED("BID"),
  WATCH_CANCELED("BID"),
  COMMENT_NEW("COMMUNITY"),
  MATCH_NEW("BID"),
  AGENCY_NEW("BID"),
  MEMBER_JOINED("COMMUNITY");

  private final String group;

  NotificationType(String group) {
    this.group = group;
  }

  /** 알림함 묶음 이름 (BID 또는 COMMUNITY). */
  public String group() {
    return group;
  }
}
