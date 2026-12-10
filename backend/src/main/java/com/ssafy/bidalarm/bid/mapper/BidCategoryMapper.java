package com.ssafy.bidalarm.bid.mapper;

import com.ssafy.bidalarm.bid.domain.BidCategoryCount;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 분류별 건수 조회. FR-BID-02.18, BUG-1306 */
@Mapper
public interface BidCategoryMapper {

  /** 최신 차수 기준 (대분류, 중분류)별 마감 전 공고 건수. 조건 없음. */
  default List<BidCategoryCount> countByCategory(LocalDateTime now) {
    return countByFilter(
        now, false, true, List.of(), null, null, null, null, null, null, null, null);
  }

  /**
   * 검색 조건(searchWhere)에 맞는 공고의 분류별 건수. {@code includeClosed}는 WHERE용이라 서비스가 true로 고정하고, 마감 지난 공고를
   * 셀지는 {@code countClosed}가 정한다.
   */
  List<BidCategoryCount> countByFilter(
      @Param("now") LocalDateTime now,
      @Param("countClosed") boolean countClosed,
      @Param("includeClosed") boolean includeClosed,
      @Param("keywords") List<String> keywords,
      @Param("agency") String agency,
      @Param("agencyCode") String agencyCode,
      @Param("minPrice") Long minPrice,
      @Param("maxPrice") Long maxPrice,
      @Param("closeFromAt") LocalDateTime closeFromAt,
      @Param("closeToBefore") LocalDateTime closeToBefore,
      @Param("category") String category,
      @Param("negotiationCode") String negotiationCode);
}
