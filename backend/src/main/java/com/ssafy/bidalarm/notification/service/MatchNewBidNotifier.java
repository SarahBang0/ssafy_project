package com.ssafy.bidalarm.notification.service;

import com.ssafy.bidalarm.company.service.CompanyConditionService;
import com.ssafy.bidalarm.match.service.RecommendedBidReader;
import com.ssafy.bidalarm.notification.mapper.MatchNewBidMapper;
import java.time.Clock;
import org.springframework.stereotype.Component;

/** 맞춤 새 공고 알림 만들기. FR-NOTI-01.6 (빈 껍데기) */
@Component
public class MatchNewBidNotifier {

  public MatchNewBidNotifier(
      MatchNewBidMapper mapper,
      CompanyConditionService conditionService,
      RecommendedBidReader reader,
      NotificationWriter writer,
      Clock clock) {}

  /** 새로 저장된 알림 건수를 돌려준다. */
  public int run() {
    throw new UnsupportedOperationException("FR-NOTI-01.6 미구현");
  }
}
