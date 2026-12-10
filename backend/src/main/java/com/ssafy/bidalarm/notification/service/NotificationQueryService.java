package com.ssafy.bidalarm.notification.service;

import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.mapper.MemberMapper;
import com.ssafy.bidalarm.notification.NotificationType;
import com.ssafy.bidalarm.notification.dto.NotificationListResponse;
import com.ssafy.bidalarm.notification.dto.UnreadCountResponse;
import com.ssafy.bidalarm.notification.mapper.NotificationMapper;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/** 알림함 조회. FR-NOTI-02.1 */
@Service
public class NotificationQueryService {

  private static final int DEFAULT_SIZE = 20;
  private static final int MAX_SIZE = 100;

  private static final Map<String, List<String>> GROUP_TYPES =
      Arrays.stream(NotificationType.values())
          .collect(
              Collectors.groupingBy(
                  NotificationType::group,
                  Collectors.mapping(NotificationType::name, Collectors.toList())));

  private final MemberMapper memberMapper;
  private final NotificationMapper notificationMapper;

  public NotificationQueryService(
      MemberMapper memberMapper, NotificationMapper notificationMapper) {
    this.memberMapper = memberMapper;
    this.notificationMapper = notificationMapper;
  }

  public NotificationListResponse list(AuthMember member, Integer page, Integer size) {
    return list(member, page, size, null);
  }

  public NotificationListResponse list(
      AuthMember member, Integer page, Integer size, String group) {
    requireActive(member);
    int p = page == null ? 1 : page;
    int s = size == null ? DEFAULT_SIZE : size;
    if (p < 1 || s < 1 || s > MAX_SIZE) {
      throw new BusinessException(ErrorCode.INVALID_INPUT);
    }
    List<String> types = null;
    if (group != null) {
      types = GROUP_TYPES.get(group);
      if (types == null) {
        throw new BusinessException(ErrorCode.INVALID_INPUT);
      }
    }
    long offset = (long) (p - 1) * s;
    return new NotificationListResponse(
        notificationMapper.findPage(member.memberId(), types, s, offset),
        p,
        s,
        notificationMapper.count(member.memberId(), types));
  }

  /** FR-NOTI-02.2 안 읽은 알림 수. 캐시 없이 매번 센다. */
  public UnreadCountResponse unreadCount(AuthMember member) {
    requireActive(member);
    return new UnreadCountResponse(
        notificationMapper.countUnread(member.memberId()),
        notificationMapper.countUnreadByType(member.memberId(), "COMMENT_NEW"));
  }

  private void requireActive(AuthMember member) {
    if (memberMapper.findActiveInfoById(member.memberId()) == null) {
      throw new BusinessException(ErrorCode.UNAUTHORIZED);
    }
  }
}
