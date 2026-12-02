package com.ssafy.bidalarm.watch.mapper;

import com.ssafy.bidalarm.watch.domain.BrokenWatch;
import com.ssafy.bidalarm.watch.domain.WatchBidRow;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 내 찜 목록 조회. FR-WATCH-03.1 */
@Mapper
public interface WatchListMapper {

  /** 그 회사의 공고 찜과 최신 차수 공고. 공고 행이 없는 찜은 빠진다. watch.id 내림차순, 앞에서 limit개. */
  List<WatchBidRow> findBidWatches(@Param("companyId") long companyId, @Param("limit") int limit);

  /** {@link #findBidWatches}와 같은 조건의 전체 건수. */
  long countBidWatches(@Param("companyId") long companyId);

  /** 그 회사의 공고 찜 중 bid_notice 행이 하나도 없는 것 (WARN 로그용). */
  List<BrokenWatch> findBidWatchesWithoutNotice(@Param("companyId") long companyId);
}
