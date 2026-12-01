package com.ssafy.bidalarm.bid.mapper;

import com.ssafy.bidalarm.bid.domain.BidCategoryCount;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 분류별 건수 조회. FR-BID-02.18 */
@Mapper
public interface BidCategoryMapper {

  /** 최신 차수 기준 (대분류, 중분류)별 마감 전 공고 건수. */
  List<BidCategoryCount> countByCategory(@Param("now") LocalDateTime now);
}
