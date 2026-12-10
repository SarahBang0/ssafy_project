package com.ssafy.bidalarm.bid.mapper;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.service.BidSort;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 공고 목록 검색. FR-BID-02.1 */
@Mapper
public interface BidSearchMapper {

  long count(
      @Param("includeClosed") boolean includeClosed,
      @Param("now") LocalDateTime now,
      @Param("keywords") List<String> keywords,
      @Param("agency") String agency,
      @Param("agencyCode") String agencyCode,
      @Param("minPrice") Long minPrice,
      @Param("maxPrice") Long maxPrice,
      @Param("closeFromAt") LocalDateTime closeFromAt,
      @Param("closeToBefore") LocalDateTime closeToBefore,
      @Param("category") String category,
      @Param("negotiationCode") String negotiationCode);

  List<BidNotice> find(
      @Param("includeClosed") boolean includeClosed,
      @Param("now") LocalDateTime now,
      @Param("keywords") List<String> keywords,
      @Param("agency") String agency,
      @Param("agencyCode") String agencyCode,
      @Param("minPrice") Long minPrice,
      @Param("maxPrice") Long maxPrice,
      @Param("closeFromAt") LocalDateTime closeFromAt,
      @Param("closeToBefore") LocalDateTime closeToBefore,
      @Param("category") String category,
      @Param("negotiationCode") String negotiationCode,
      @Param("sort") BidSort sort,
      @Param("limit") int limit,
      @Param("offset") long offset);
}
