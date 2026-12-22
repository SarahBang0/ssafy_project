package com.ssafy.bidalarm.match.mapper;

import com.ssafy.bidalarm.match.domain.ScoredPreSpec;
import com.ssafy.bidalarm.match.service.RecommendedPreSpecSort;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 맞춤 사전규격 조회 매퍼 (FR-MATCH-01.6·01.20). */
@Mapper
public interface RecommendedPreSpecMapper {

  long count(
      @Param("now") LocalDateTime now,
      @Param("excludeWords") List<List<String>> excludeWords,
      @Param("budgetMin") Long budgetMin,
      @Param("budgetMax") Long budgetMax,
      @Param("includeWords") List<List<String>> includeWords);

  List<ScoredPreSpec> find(
      @Param("now") LocalDateTime now,
      @Param("excludeWords") List<List<String>> excludeWords,
      @Param("budgetMin") Long budgetMin,
      @Param("budgetMax") Long budgetMax,
      @Param("includeWords") List<List<String>> includeWords,
      @Param("sort") RecommendedPreSpecSort sort,
      @Param("limit") int limit,
      @Param("offset") long offset);
}
