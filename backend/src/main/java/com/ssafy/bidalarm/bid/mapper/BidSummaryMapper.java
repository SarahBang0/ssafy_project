package com.ssafy.bidalarm.bid.mapper;

import com.ssafy.bidalarm.bid.domain.BidSummaryRow;
import java.time.LocalDateTime;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface BidSummaryMapper {

  /** 요약이 이미 저장돼 있는지. FR-AI-02.3 */
  boolean exists(@Param("bidNo") String bidNo, @Param("bidOrd") String bidOrd);

  /** 없을 때만 넣고 들어간 행 수를 돌려준다(0이면 이미 있음). FR-AI-02.3 */
  int insertIgnore(
      @Param("bidNo") String bidNo,
      @Param("bidOrd") String bidOrd,
      @Param("linesJson") String linesJson,
      @Param("madeAt") LocalDateTime madeAt);

  /** 그 차수의 요약 한 행. FR-AI-02.5 */
  Optional<BidSummaryRow> find(@Param("bidNo") String bidNo, @Param("bidOrd") String bidOrd);
}
