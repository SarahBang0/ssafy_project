package com.ssafy.bidalarm.watch.mapper;

import com.ssafy.bidalarm.watch.domain.GeneratedWatchId;
import com.ssafy.bidalarm.watch.domain.WatchRef;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 공고 찜·해제. FR-WATCH-01.1 */
@Mapper
public interface WatchMapper {

  /** 그 회사의 해당 공고 찜. 없으면 null. */
  WatchRef findByCompanyAndBidNo(@Param("companyId") long companyId, @Param("bidNo") String bidNo);

  /** bid 테이블에 그 공고번호가 있는지. */
  boolean existsBid(@Param("bidNo") String bidNo);

  /** 단계 NOTICE로 공고 찜 행 추가. 같은 (회사, 공고)가 이미 있으면 DuplicateKeyException. 생성 id는 generated.id. */
  void insertBidWatch(
      @Param("companyId") long companyId,
      @Param("bidNo") String bidNo,
      @Param("memberId") long memberId,
      @Param("generated") GeneratedWatchId generated);

  /** 그 회사의 해당 공고 찜 행만 삭제 (없으면 0). */
  int deleteByCompanyAndBidNo(@Param("companyId") long companyId, @Param("bidNo") String bidNo);
}
