package com.ssafy.bidalarm.bid.mapper;

import com.ssafy.bidalarm.bid.domain.BidNotice;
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

  /** 마감 임박(지금 이후 ~ endExclusive 미만) 공고 건수. FR-BID-01.3 */
  long countClosingSoon(
      @Param("now") LocalDateTime now, @Param("endExclusive") LocalDateTime endExclusive);

  /** 마감 임박 공고의 최신 차수 행, 앞에서 limit건. FR-BID-01.3 */
  List<BidNotice> findClosingSoon(
      @Param("now") LocalDateTime now,
      @Param("endExclusive") LocalDateTime endExclusive,
      @Param("limit") int limit);
}
