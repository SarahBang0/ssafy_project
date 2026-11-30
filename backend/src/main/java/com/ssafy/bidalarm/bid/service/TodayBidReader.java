package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.mapper.HomeBidMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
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

  public HomeSection read(int limit) {
    LocalDateTime now = LocalDateTime.now(clock.withZone(KST));
    LocalDateTime todayStart = now.toLocalDate().atStartOfDay();
    LocalDateTime tomorrowStart = todayStart.plusDays(1);
    return new HomeSection(
        mapper.countToday(todayStart, tomorrowStart, now),
        mapper.findToday(todayStart, tomorrowStart, now, limit));
  }
}
