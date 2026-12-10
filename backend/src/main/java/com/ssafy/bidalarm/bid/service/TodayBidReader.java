package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.mapper.HomeBidMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import org.springframework.stereotype.Service;

/** 오늘 올라온 공고 조회. FR-BID-01.2 */
@Service
public class TodayBidReader {

  static final ZoneId KST = ZoneId.of("Asia/Seoul");

  private final Clock clock;
  private final HomeBidMapper mapper;

  public TodayBidReader(Clock clock, HomeBidMapper mapper) {
    this.clock = clock;
    this.mapper = mapper;
  }

  /** 오늘 올라온 공고의 분야 카드(건수 상위, 분야별 앞쪽 공고). BUG-1348 */
  public List<TodayField> readFields() {
    return List.of();
  }

  public HomeSection read(int limit) {
    LocalDateTime now = LocalDateTime.now(clock.withZone(KST));
    LocalDateTime todayStart = now.toLocalDate().atStartOfDay();
    LocalDateTime tomorrowStart = todayStart.plusDays(1);
    return new HomeSection(
        mapper.countToday(todayStart, tomorrowStart, now),
        mapper.findToday(todayStart, tomorrowStart, now, limit));
  }
}
