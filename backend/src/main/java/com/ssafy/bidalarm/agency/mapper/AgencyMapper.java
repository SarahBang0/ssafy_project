package com.ssafy.bidalarm.agency.mapper;

import com.ssafy.bidalarm.agency.dto.AgencyDetail;
import com.ssafy.bidalarm.bid.domain.BidNotice;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface AgencyMapper {

  /** 코드가 없을 때만 (코드, 이름) 한 행을 넣는다. 이미 있으면 아무것도 바꾸지 않는다. FR-REVIEW-01.1 */
  void insertIfAbsent(@Param("code") String code, @Param("name") String name);

  /** 이름이 (앞뒤 공백 뗀 채) 정확히 같은 기관이 하나일 때만 코드. FR-PRESPEC-01.12 */
  Optional<String> findSoleCodeByName(@Param("name") String name);

  /** 받은 코드 그대로 기관 번호를 찾는다. FR-REVIEW-02.1 */
  Optional<Long> findIdByCode(@Param("code") String code);

  /** 공고에 있는데 agency에 없는 코드만 코드마다 한 행씩 넣고 넣은 행 수를 돌려준다. FR-REVIEW-01.5 */
  int fillFromNotices();

  /** 받은 코드 그대로(대소문자·공백 구분) 기관을 찾는다. FR-REVIEW-01.2 */
  Optional<AgencyDetail> findByCode(@Param("code") String code);

  /** 진행 중(마감 전·NULL) 공고 수. FR-REVIEW-01.3 */
  long countOpenBids(@Param("code") String code, @Param("now") LocalDateTime now);

  /** 진행 중 공고, 마감 가까운 순. FR-REVIEW-01.3 */
  List<BidNotice> findOpenBids(
      @Param("code") String code, @Param("now") LocalDateTime now, @Param("limit") int limit);

  /** 마감 지난 것도 넣은 공고 수. FR-REVIEW-01.3 */
  long countRecentBids(@Param("code") String code);

  /** 최근 공고, 첫 차수 공고일 내림차순. FR-REVIEW-01.3 */
  List<BidNotice> findRecentBids(@Param("code") String code, @Param("limit") int limit);

  /** 최근 1년(공고일 since 이후) 공고 수. FR-REVIEW-01.10 */
  long countRecentYearBids(@Param("code") String code, @Param("since") LocalDateTime since);
}
