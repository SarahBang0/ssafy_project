package com.ssafy.bidalarm.bid.mapper;

import com.ssafy.bidalarm.bid.domain.BidOpeningHead;
import com.ssafy.bidalarm.bid.domain.BidOpeningRow;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface BidOpeningMapper {

  /** 공고의 머리. 없으면 null. FR-BID-07.2 */
  BidOpeningHead findHead(@Param("bidNo") String bidNo);

  /** 머리의 줄을 저장 순서대로. FR-BID-07.2 */
  List<BidOpeningRow> findRows(@Param("resultId") long resultId);

  /** 공고의 머리를 지운다(줄은 CASCADE). FR-BID-07.2 */
  int deleteHead(@Param("bidNo") String bidNo);

  int insertHead(
      @Param("bidNo") String bidNo,
      @Param("status") String status,
      @Param("fetchedAt") LocalDateTime fetchedAt);

  int insertRow(
      @Param("resultId") long resultId, @Param("seq") int seq, @Param("row") BidOpeningRow row);
}
