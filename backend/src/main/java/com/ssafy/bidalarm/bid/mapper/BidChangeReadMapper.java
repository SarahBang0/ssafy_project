package com.ssafy.bidalarm.bid.mapper;

import com.ssafy.bidalarm.bid.domain.BidOrdRow;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface BidChangeReadMapper {

  /** 공고번호의 모든 차수(취소 포함): 차수·상태·등록 시각. FR-BID-05.2 */
  List<BidOrdRow> findOrds(String bidNo);

  /** 변경 행이 하나라도 있는 공고번호. FR-BID-05.4 */
  List<String> findChangedBidNos(@Param("bidNos") List<String> bidNos);
}
