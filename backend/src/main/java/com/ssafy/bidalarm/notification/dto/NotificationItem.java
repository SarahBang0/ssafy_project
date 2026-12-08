package com.ssafy.bidalarm.notification.dto;

import java.time.LocalDateTime;

/** 알림 목록 한 줄. title은 조회 때 붙이고 대상이 없으면 null. FR-NOTI-02.1 */
public record NotificationItem(
    long id, String type, String linkId, String title, boolean read, LocalDateTime createdAt) {}
