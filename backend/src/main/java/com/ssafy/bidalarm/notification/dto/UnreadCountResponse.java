package com.ssafy.bidalarm.notification.dto;

/** 내 안 읽은 알림 수. FR-NOTI-02.2 */
public record UnreadCountResponse(long unreadCount, long commentUnreadCount) {}
