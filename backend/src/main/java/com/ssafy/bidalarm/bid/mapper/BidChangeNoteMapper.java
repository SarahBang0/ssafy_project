package com.ssafy.bidalarm.bid.mapper;

import com.ssafy.bidalarm.bid.domain.BidChangeNoteRow;
import com.ssafy.bidalarm.bid.domain.BidChangeNoteTarget;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface BidChangeNoteMapper {

  /** 해설이 이미 저장돼 있는지. FR-AI-06.3 */
  boolean exists(@Param("bidNo") String bidNo, @Param("bidOrd") String bidOrd);

  /** 없을 때만 넣고 들어간 행 수를 돌려준다(0이면 이미 있음). FR-AI-06.3 */
  int insertIgnore(
      @Param("bidNo") String bidNo,
      @Param("bidOrd") String bidOrd,
      @Param("noteText") String noteText,
      @Param("madeAt") LocalDateTime madeAt);

  /** 공고의 차수별 해설 행. FR-AI-06.5 */
  List<BidChangeNoteRow> findByBidNo(@Param("bidNo") String bidNo);

  /** 해설을 만들 후보를 등록 시각 최신순으로 읽는다. FR-AI-06.4 */
  List<BidChangeNoteTarget> findTargets(
      @Param("now") LocalDateTime now, @Param("limit") int limit, @Param("offset") long offset);
}
