package com.ssafy.bidalarm.notification.service;

import org.springframework.stereotype.Component;

/** 초대 코드로 합류한 회원을 대표에게 알리기. FR-USER-07.21 (빈 껍데기). */
@Component
public class MemberJoinNotifier {

  public void notifyJoined(long companyId, long newMemberId) {}
}
