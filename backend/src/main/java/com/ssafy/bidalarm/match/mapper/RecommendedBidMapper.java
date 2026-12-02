package com.ssafy.bidalarm.match.mapper;

import com.ssafy.bidalarm.match.domain.ScoredBidNotice;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 맞춤 공고 조회 매퍼 (FR-MATCH-01.1·01.2). */
@Mapper
public interface RecommendedBidMapper {

  long count(
      @Param("now") LocalDateTime now,
      @Param("negotiationCode") String negotiationCode,
      @Param("excludeWords") List<List<String>> excludeWords,
      @Param("budgetMin") Long budgetMin,
      @Param("budgetMax") Long budgetMax);

  List<ScoredBidNotice> find(
      @Param("now") LocalDateTime now,
      @Param("negotiationCode") String negotiationCode,
      @Param("excludeWords") List<List<String>> excludeWords,
      @Param("budgetMin") Long budgetMin,
      @Param("budgetMax") Long budgetMax,
      @Param("limit") int limit,
      @Param("offset") long offset);
}
