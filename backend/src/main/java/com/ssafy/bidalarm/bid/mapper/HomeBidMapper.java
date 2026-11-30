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
}
