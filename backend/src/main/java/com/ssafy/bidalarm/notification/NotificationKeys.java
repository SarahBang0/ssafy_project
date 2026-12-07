package com.ssafy.bidalarm.notification;

/** 알림 대상 키 만들기. FR-NOTI-01.1 */
public final class NotificationKeys {

  private NotificationKeys() {}

  public static String bidOrd(String bidNo, String bidOrd) {
    return bidNo + "-" + bidOrd;
  }
}
