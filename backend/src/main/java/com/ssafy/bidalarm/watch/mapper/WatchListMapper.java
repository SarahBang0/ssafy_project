package com.ssafy.bidalarm.watch.mapper;

import com.ssafy.bidalarm.watch.domain.BrokenWatch;
import com.ssafy.bidalarm.watch.domain.WatchRow;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 내 찜 목록 조회. FR-WATCH-03.1·03.3·03.4 */
@Mapper
public interface WatchListMapper {

  /**
   * 그 회사의 공고 찜(최신 차수 공고)과 사전규격 찜을 한 쿼리로 합쳐 마감순(마감 전 오름차순 → 마감 지난 최근순 → 마감 없음, 동률은 watch.id 내림차순)으로
   * offset건을 건너뛰고 limit개. 공고 행이 없는 공고 찜은 빠진다.
   */
  List<WatchRow> findWatches(
      @Param("companyId") long companyId,
      @Param("now") LocalDateTime now,
      @Param("limit") int limit,
      @Param("offset") long offset);

  /** {@link #findWatches}와 같은 조건의 전체 건수 (공고 찜 + 사전규격 찜). */
  long countWatches(@Param("companyId") long companyId);

  /** 그 회사의 공고 찜 중 bid_notice 행이 하나도 없는 것 (WARN 로그용). */
  List<BrokenWatch> findBidWatchesWithoutNotice(@Param("companyId") long companyId);
}
