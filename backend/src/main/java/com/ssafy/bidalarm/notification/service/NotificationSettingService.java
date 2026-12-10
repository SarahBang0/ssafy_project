package com.ssafy.bidalarm.notification.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.mapper.MemberMapper;
import com.ssafy.bidalarm.notification.NotificationType;
import com.ssafy.bidalarm.notification.dto.NotificationSettingItem;
import com.ssafy.bidalarm.notification.dto.NotificationSettingsResponse;
import com.ssafy.bidalarm.notification.mapper.NotificationMuteMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.Set;
import org.springframework.stereotype.Service;

/** 내 알림 설정 보기·바꾸기. FR-NOTI-04.3·04.4 */
@Service
public class NotificationSettingService {

  private final MemberMapper memberMapper;
  private final NotificationMuteMapper muteMapper;
  private final Clock clock;
  private final ObjectMapper objectMapper;

  public NotificationSettingService(
      MemberMapper memberMapper,
      NotificationMuteMapper muteMapper,
      Clock clock,
      ObjectMapper objectMapper) {
    this.memberMapper = memberMapper;
    this.muteMapper = muteMapper;
    this.clock = clock;
    this.objectMapper = objectMapper;
  }

  /** 확인 순서: 탈퇴 401, 주소 종류 400, 본문 400 (FR-NOTI-04.4). enabled는 JSON true/false만 받는다. */
  public NotificationSettingItem update(AuthMember member, String type, String body) {
    if (memberMapper.findActiveInfoById(member.memberId()) == null) {
      throw new BusinessException(ErrorCode.UNAUTHORIZED);
    }
    if (Arrays.stream(NotificationType.values()).noneMatch(t -> t.name().equals(type))) {
      throw new BusinessException(ErrorCode.INVALID_INPUT);
    }
    boolean enabled = parseEnabled(body);
    if (enabled) {
      muteMapper.unmute(member.memberId(), type);
    } else {
      LocalDateTime now =
          LocalDateTime.now(clock.withZone(ZoneId.of("Asia/Seoul")))
              .truncatedTo(ChronoUnit.SECONDS);
      muteMapper.mute(member.memberId(), type, now);
    }
    return new NotificationSettingItem(type, enabled);
  }

  private boolean parseEnabled(String body) {
    try {
      JsonNode enabled = body == null ? null : objectMapper.readTree(body).get("enabled");
      if (enabled == null || !enabled.isBoolean()) {
        throw new BusinessException(ErrorCode.INVALID_INPUT);
      }
      return enabled.booleanValue();
    } catch (JsonProcessingException e) {
      throw new BusinessException(ErrorCode.INVALID_INPUT);
    }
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
