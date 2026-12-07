package com.ssafy.bidalarm.notification.service;

import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.member.mapper.MemberMapper;
import com.ssafy.bidalarm.notification.mapper.NotificationMapper;
import java.time.Clock;
import org.springframework.stereotype.Service;

/** 알림 읽음 처리. FR-NOTI-02.3 (Red 껍데기) */
@Service
public class NotificationReadService {

  public NotificationReadService(
      MemberMapper memberMapper, NotificationMapper notificationMapper, Clock clock) {}

  public void markRead(AuthMember member, long id) {
    throw new UnsupportedOperationException("FR-NOTI-02.3 미구현");
  }
}
