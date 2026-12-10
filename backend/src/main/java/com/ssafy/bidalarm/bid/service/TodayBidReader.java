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

  private static final int FIELD_LIMIT = 3;
  private static final int FIELD_ITEM_LIMIT = 5;

  private final Clock clock;
  private final HomeBidMapper mapper;

  public TodayBidReader(Clock clock, HomeBidMapper mapper) {
    this.clock = clock;
    this.mapper = mapper;
  }

  /** 오늘 올라온 공고의 분야 카드(건수 상위, 분야별 앞쪽 공고). BUG-1348 */
  public List<TodayField> readFields() {
    LocalDateTime now = LocalDateTime.now(clock.withZone(KST));
    LocalDateTime todayStart = now.toLocalDate().atStartOfDay();
    LocalDateTime tomorrowStart = todayStart.plusDays(1);
    return mapper.findTodayFieldCounts(todayStart, tomorrowStart, now, FIELD_LIMIT).stream()
        .map(
            c ->
                new TodayField(
                    c.name(),
                    c.count(),
                    mapper.findTodayByField(
                        todayStart, tomorrowStart, now, c.name(), FIELD_ITEM_LIMIT)))
        .toList();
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
