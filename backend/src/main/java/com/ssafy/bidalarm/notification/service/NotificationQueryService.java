package com.ssafy.bidalarm.notification.service;

import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.mapper.MemberMapper;
import com.ssafy.bidalarm.notification.dto.NotificationListResponse;
import com.ssafy.bidalarm.notification.dto.UnreadCountResponse;
import com.ssafy.bidalarm.notification.mapper.NotificationMapper;
import org.springframework.stereotype.Service;

/** 알림함 조회. FR-NOTI-02.1 */
@Service
public class NotificationQueryService {

  private static final int DEFAULT_SIZE = 20;
  private static final int MAX_SIZE = 100;

  private final MemberMapper memberMapper;
  private final NotificationMapper notificationMapper;

  public NotificationQueryService(
      MemberMapper memberMapper, NotificationMapper notificationMapper) {
    this.memberMapper = memberMapper;
    this.notificationMapper = notificationMapper;
  }

  public NotificationListResponse list(AuthMember member, Integer page, Integer size) {
    if (memberMapper.findActiveInfoById(member.memberId()) == null) {
      throw new BusinessException(ErrorCode.UNAUTHORIZED);
    }
    int p = page == null ? 1 : page;
    int s = size == null ? DEFAULT_SIZE : size;
    if (p < 1 || s < 1 || s > MAX_SIZE) {
      throw new BusinessException(ErrorCode.INVALID_INPUT);
    }
    long offset = (long) (p - 1) * s;
    return new NotificationListResponse(
        notificationMapper.findPage(member.memberId(), s, offset),
        p,
        s,
        notificationMapper.count(member.memberId()));
  }

  public UnreadCountResponse unreadCount(AuthMember member) {
    throw new UnsupportedOperationException("FR-NOTI-02.2 미구현");
  }
}
