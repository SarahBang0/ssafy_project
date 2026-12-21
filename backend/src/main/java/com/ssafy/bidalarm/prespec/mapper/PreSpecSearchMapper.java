package com.ssafy.bidalarm.prespec.mapper;

import com.ssafy.bidalarm.bid.service.BidSort;
import com.ssafy.bidalarm.prespec.domain.PreSpec;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 사전규격 목록 검색. FR-BID-02.34 */
@Mapper
public interface PreSpecSearchMapper {

  long count(@Param("includeClosed") boolean includeClosed, @Param("now") LocalDateTime now);

  List<PreSpec> find(
      @Param("includeClosed") boolean includeClosed,
      @Param("now") LocalDateTime now,
      @Param("sort") BidSort sort,
      @Param("size") int size,
      @Param("offset") long offset);
}
