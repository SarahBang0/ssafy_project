package com.ssafy.bidalarm.match.mapper;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 맞춤 공고 조회 매퍼 (FR-MATCH-01.1). */
@Mapper
public interface RecommendedBidMapper {

  long count(@Param("now") LocalDateTime now, @Param("negotiationCode") String negotiationCode);

  List<BidNotice> find(
      @Param("now") LocalDateTime now,
      @Param("negotiationCode") String negotiationCode,
      @Param("limit") int limit,
      @Param("offset") long offset);
}
