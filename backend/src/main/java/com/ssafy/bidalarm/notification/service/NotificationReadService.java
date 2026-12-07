package com.ssafy.bidalarm.notification.service;

import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.mapper.MemberMapper;
import com.ssafy.bidalarm.notification.dto.ReadAllResponse;
import com.ssafy.bidalarm.notification.mapper.NotificationMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import org.springframework.stereotype.Service;

/** 알림 읽음 처리. FR-NOTI-02.3·02.4 */
@Service
public class NotificationReadService {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");

  private final MemberMapper memberMapper;
  private final NotificationMapper notificationMapper;
  private final Clock clock;

  public NotificationReadService(
      MemberMapper memberMapper, NotificationMapper notificationMapper, Clock clock) {
    this.memberMapper = memberMapper;
    this.notificationMapper = notificationMapper;
    this.clock = clock;
  }

  /** 내 알림 한 건을 읽음으로 한다. 이미 읽었으면 그대로 성공, 없거나 남의 것이면 404. */
  public void markRead(AuthMember member, long id) {
    LocalDateTime now = checkActiveAndNow(member);
    if (notificationMapper.markRead(id, member.memberId(), now) == 0
        && !notificationMapper.existsByIdAndMember(id, member.memberId())) {
      throw new BusinessException(ErrorCode.NOTIFICATION_NOT_FOUND);
    }
  }

  /** FR-NOTI-02.4 내 안 읽은 알림을 모두 읽음으로. */
  public ReadAllResponse markAllRead(AuthMember member) {
    LocalDateTime now = checkActiveAndNow(member);
    return new ReadAllResponse(notificationMapper.markAllRead(member.memberId(), now));
  }

  private LocalDateTime checkActiveAndNow(AuthMember member) {
    if (memberMapper.findActiveInfoById(member.memberId()) == null) {
      throw new BusinessException(ErrorCode.UNAUTHORIZED);
    }
    return LocalDateTime.now(clock.withZone(KST)).truncatedTo(ChronoUnit.SECONDS);
  }
}
