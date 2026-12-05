package com.ssafy.bidalarm.bid.mapper;

import com.ssafy.bidalarm.bid.domain.BidChangeNotice;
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

  /** 취소 차수까지 센 차수 수. FR-DATA-06.3 */
  int countOrds(String bidNo);

  /** bid 행을 FOR UPDATE로 잠그고 공고번호를 돌려준다. FR-DATA-06.3 */
  String lockBid(String bidNo);

  /** CANCELED를 뺀 차수의 비교 값, 차수 오름차순. FR-DATA-06.3 */
  List<BidChangeNotice> findActiveNotices(String bidNo);

  /** 취소 차수까지 세어 차수가 2개 이상인 공고번호, 오름차순. FR-DATA-06.5 */
  List<String> findBidNosWithMultipleOrds();
}
