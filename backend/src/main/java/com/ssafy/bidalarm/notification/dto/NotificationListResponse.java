package com.ssafy.bidalarm.notification.dto;

import java.util.List;

/** 내 알림 목록 한 쪽. FR-NOTI-02.1 */
public record NotificationListResponse(
    List<NotificationItem> items, int page, int size, long totalCount) {}
