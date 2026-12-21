package com.ssafy.bidalarm.bid.mapper;

import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 최근 본 공고 저장. FR-BID-08.1 */
@Mapper
public interface RecentBidMapper {

  int insert(
      @Param("memberId") long memberId,
      @Param("bidNo") String bidNo,
      @Param("viewedAt") LocalDateTime viewedAt);

  int updateViewedAt(
      @Param("memberId") long memberId,
      @Param("bidNo") String bidNo,
      @Param("viewedAt") LocalDateTime viewedAt);

  /** 최근 본 순서(viewed_at 내림차순, id 내림차순)로 keep개만 남기고 지운다. */
  int deleteOverLimit(@Param("memberId") long memberId, @Param("keep") int keep);
}
