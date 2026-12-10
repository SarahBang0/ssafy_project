package com.ssafy.bidalarm.bid.mapper;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.domain.TodayFieldCount;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 홈 화면 구역 조회. FR-BID-01.2 */
@Mapper
public interface HomeBidMapper {

  /** 오늘 올라온 공고 건수. */
  long countToday(
      @Param("todayStart") LocalDateTime todayStart,
      @Param("tomorrowStart") LocalDateTime tomorrowStart,
      @Param("now") LocalDateTime now);

  /** 오늘 올라온 공고의 최신 차수 행, 앞에서 limit건. */
  List<BidNotice> findToday(
      @Param("todayStart") LocalDateTime todayStart,
      @Param("tomorrowStart") LocalDateTime tomorrowStart,
      @Param("now") LocalDateTime now,
      @Param("limit") int limit);

  /** 오늘 올라온 공고의 중분류별 건수, 많은 순·이름 오름차순 앞에서 limit개. BUG-1348 */
  List<TodayFieldCount> findTodayFieldCounts(
      @Param("todayStart") LocalDateTime todayStart,
      @Param("tomorrowStart") LocalDateTime tomorrowStart,
      @Param("now") LocalDateTime now,
      @Param("limit") int limit);

  /** 오늘 올라온 공고 중 그 중분류의 최신 차수 행, 앞에서 limit건. BUG-1348 */
  List<BidNotice> findTodayByField(
      @Param("todayStart") LocalDateTime todayStart,
      @Param("tomorrowStart") LocalDateTime tomorrowStart,
      @Param("now") LocalDateTime now,
      @Param("field") String field,
      @Param("limit") int limit);

  /** 마감 임박(지금 이후 ~ endExclusive 미만) 공고 건수. FR-BID-01.3 */
  long countClosingSoon(
      @Param("now") LocalDateTime now, @Param("endExclusive") LocalDateTime endExclusive);

  /** 마감 임박 공고의 최신 차수 행, 앞에서 limit건. FR-BID-01.3 */
  List<BidNotice> findClosingSoon(
      @Param("now") LocalDateTime now,
      @Param("endExclusive") LocalDateTime endExclusive,
      @Param("limit") int limit);
}
