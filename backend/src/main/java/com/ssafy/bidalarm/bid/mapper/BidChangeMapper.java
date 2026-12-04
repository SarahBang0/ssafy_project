package com.ssafy.bidalarm.bid.mapper;

import com.ssafy.bidalarm.bid.domain.BidChangeRow;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface BidChangeMapper {

  /** 공고번호의 변경 행. 뒤 차수 오름차순, 같은 차수는 저장한 순서. FR-DATA-06.2 */
  List<BidChangeRow> findByBidNo(String bidNo);

  /** 공고번호의 변경 행을 모두 지운다. */
  void deleteByBidNo(String bidNo);

  /** 변경 행 하나를 넣는다. */
  void insert(@Param("bidNo") String bidNo, @Param("row") BidChangeRow row);
}
