package com.ssafy.bidalarm.bid.mapper;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface BidNoticeMapper {

  /** 공고번호의 최신 차수(MAX bid_ord) 한 행. 없으면 empty. */
  Optional<BidNotice> findLatestByBidNo(@Param("bidNo") String bidNo);
}
