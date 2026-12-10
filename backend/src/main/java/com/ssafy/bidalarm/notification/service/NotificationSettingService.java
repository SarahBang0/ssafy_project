package com.ssafy.bidalarm.notification.service;

import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.notification.dto.NotificationSettingsResponse;
import org.springframework.stereotype.Service;

/** 내 알림 설정 보기. FR-NOTI-04.3 (껍데기) */
@Service
public class NotificationSettingService {

  public NotificationSettingsResponse settings(AuthMember member) {
    throw new UnsupportedOperationException();
  }
}
