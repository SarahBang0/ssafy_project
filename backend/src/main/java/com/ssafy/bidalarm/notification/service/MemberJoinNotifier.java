package com.ssafy.bidalarm.notification.service;

import com.ssafy.bidalarm.notification.mapper.MemberJoinNotifyMapper;
import org.springframework.stereotype.Component;

/** 초대 코드로 합류한 회원을 대표에게 알리기. FR-USER-07.21 */
@Component
public class MemberJoinNotifier {

  private final MemberJoinNotifyMapper mapper;
  private final NotificationWriter writer;

  public MemberJoinNotifier(MemberJoinNotifyMapper mapper, NotificationWriter writer) {
    this.mapper = mapper;
    this.writer = writer;
  }

  public void notifyJoined(long companyId, long newMemberId) {
    var targets = mapper.findTargets(companyId, newMemberId);
    if (!targets.isEmpty()) {
      writer.saveAll(targets);
    }
  }
}
