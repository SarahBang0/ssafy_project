package com.ssafy.bidalarm.notification.service;

import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.notification.dto.NotificationListResponse;
import org.springframework.stereotype.Service;

/** 알림함 조회. FR-NOTI-02.1 (빈 껍데기: 구현은 Green) */
@Service
public class NotificationQueryService {

  public NotificationListResponse list(AuthMember member, Integer page, Integer size) {
    throw new UnsupportedOperationException("FR-NOTI-02.1 미구현");
  }
}
