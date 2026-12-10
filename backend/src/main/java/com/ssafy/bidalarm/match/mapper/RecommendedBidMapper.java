package com.ssafy.bidalarm.match.mapper;

import com.ssafy.bidalarm.match.domain.ScoredBidNotice;
import com.ssafy.bidalarm.match.service.RecommendedBidSort;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 맞춤 공고 조회 매퍼 (FR-MATCH-01.1~01.3·01.9·01.19). */
@Mapper
public interface RecommendedBidMapper {

  long count(
      @Param("now") LocalDateTime now,
      @Param("negotiationCode") String negotiationCode,
      @Param("excludeWords") List<List<String>> excludeWords,
      @Param("budgetMin") Long budgetMin,
      @Param("budgetMax") Long budgetMax,
      @Param("includeWords") List<List<String>> includeWords,
      @Param("categories") List<String> categories);

  /** 맞춤 조건에 맞고 weekEnd 전에 마감하는 공고 수 (FR-BID-01.23). */
  long countClosingBefore(
      @Param("now") LocalDateTime now,
      @Param("weekEnd") LocalDateTime weekEnd,
      @Param("negotiationCode") String negotiationCode,
      @Param("excludeWords") List<List<String>> excludeWords,
      @Param("budgetMin") Long budgetMin,
      @Param("budgetMax") Long budgetMax,
      @Param("includeWords") List<List<String>> includeWords,
      @Param("categories") List<String> categories);

  List<ScoredBidNotice> find(
      @Param("now") LocalDateTime now,
      @Param("negotiationCode") String negotiationCode,
      @Param("excludeWords") List<List<String>> excludeWords,
      @Param("budgetMin") Long budgetMin,
      @Param("budgetMax") Long budgetMax,
      @Param("includeWords") List<List<String>> includeWords,
      @Param("categories") List<String> categories,
      @Param("sort") RecommendedBidSort sort,
      @Param("limit") int limit,
      @Param("offset") long offset);
}
