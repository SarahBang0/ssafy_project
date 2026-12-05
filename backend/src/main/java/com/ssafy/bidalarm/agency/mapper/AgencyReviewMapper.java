package com.ssafy.bidalarm.agency.mapper;

import com.ssafy.bidalarm.agency.dto.AgencyReviewInsert;
import com.ssafy.bidalarm.agency.dto.AgencyReviewRow;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface AgencyReviewMapper {

  /** 이 회원이 이 기관에 쓴 리뷰 번호. 없으면 비어 있다. FR-REVIEW-02.1 */
  Optional<Long> findReviewId(@Param("memberId") long memberId, @Param("agencyId") long agencyId);

  /** 리뷰 한 줄을 넣는다. (회원, 기관)이 이미 있으면 DuplicateKeyException. FR-REVIEW-02.1 */
  void insert(AgencyReviewInsert insert);

  /** FR-REVIEW-02.2 한 쪽. sort는 "latest" 또는 "rating". */
  List<AgencyReviewRow> findPage(
      @Param("agencyId") long agencyId,
      @Param("sort") String sort,
      @Param("limit") int limit,
      @Param("offset") long offset);

  /** FR-REVIEW-02.2 이 기관의 리뷰 수 */
  long count(@Param("agencyId") long agencyId);
}
