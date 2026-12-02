package com.ssafy.bidalarm.bid.mapper;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.domain.CleanedBidNotice;
import java.time.LocalDateTime;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface BidNoticeMapper {

  /** 공고번호의 최신 차수(MAX bid_ord) 한 행. 없으면 empty. */
  Optional<BidNotice> findLatestByBidNo(@Param("bidNo") String bidNo);

  /** (공고번호, 차수) 한 행의 정제 칼럼. rawJson은 읽지 않아 null. 없으면 empty. FR-DATA-05.3 */
  Optional<CleanedBidNotice> findCleanedByKey(
      @Param("bidNo") String bidNo, @Param("bidOrd") String bidOrd);

  /** bid에 공고번호가 없으면 만든다 (INSERT IGNORE). FR-DATA-01.4 */
  void insertBidIgnore(@Param("bidNo") String bidNo);

  /** (공고번호, 차수)로 넣거나 갱신한다. 갱신 때 status는 건드리지 않는다. FR-DATA-01.4 */
  void upsertNotice(
      @Param("notice") CleanedBidNotice notice, @Param("collectedAt") LocalDateTime collectedAt);

  /** notice_kind가 '취소공고'인 행의 status를 CANCELED로 바꾼다. 바뀐 행 수. FR-DATA-02.2 */
  int markCanceledNotices();

  /** 공고 행(id)의 raw_json 한 칸 (raw_json은 NOT NULL, 호출부는 있는 행의 id만 넘긴다). FR-BID-03.5 */
  String findRawJson(@Param("id") Long id);
}
