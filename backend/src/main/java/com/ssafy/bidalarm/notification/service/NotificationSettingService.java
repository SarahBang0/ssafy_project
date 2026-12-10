package com.ssafy.bidalarm.notification.service;

import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.mapper.MemberMapper;
import com.ssafy.bidalarm.notification.NotificationType;
import com.ssafy.bidalarm.notification.dto.NotificationSettingItem;
import com.ssafy.bidalarm.notification.dto.NotificationSettingsResponse;
import com.ssafy.bidalarm.notification.mapper.NotificationMuteMapper;
import java.util.Arrays;
import java.util.Set;
import org.springframework.stereotype.Service;

/** 내 알림 설정 보기. FR-NOTI-04.3 */
@Service
public class NotificationSettingService {

  private final MemberMapper memberMapper;
  private final NotificationMuteMapper muteMapper;

  public NotificationSettingService(MemberMapper memberMapper, NotificationMuteMapper muteMapper) {
    this.memberMapper = memberMapper;
    this.muteMapper = muteMapper;
  }

  public NotificationSettingsResponse settings(AuthMember member) {
    if (memberMapper.findActiveInfoById(member.memberId()) == null) {
      throw new BusinessException(ErrorCode.UNAUTHORIZED);
    }
    Set<String> muted = Set.copyOf(muteMapper.findMutedTypes(member.memberId()));
    return new NotificationSettingsResponse(
        Arrays.stream(NotificationType.values())
            .map(t -> new NotificationSettingItem(t.name(), !muted.contains(t.name())))
            .toList());
  }
}
