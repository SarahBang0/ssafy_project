package com.ssafy.bidalarm.agency.mapper;

import com.ssafy.bidalarm.agency.dto.AgencyReviewInsert;
import com.ssafy.bidalarm.agency.dto.AgencyReviewRatingRow;
import com.ssafy.bidalarm.agency.dto.AgencyReviewRow;
import com.ssafy.bidalarm.agency.dto.ParticipationCandidate;
import com.ssafy.bidalarm.agency.dto.ParticipationRow;
import com.ssafy.bidalarm.agency.dto.ReviewListRow;
import java.time.LocalDateTime;
import java.util.Collection;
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

  /** FR-REVIEW-06.1 기관 가리지 않는 한 쪽. 정렬은 findPage와 같다. memberId가 있으면 그 회원의 리뷰만 (FR-MYPAGE-02.3). */
  List<ReviewListRow> findAllPage(
      @Param("sort") String sort,
      @Param("q") String q,
      @Param("memberId") Long memberId,
      @Param("limit") int limit,
      @Param("offset") long offset);

  /** FR-REVIEW-06.1·06.3 전체 리뷰 수. q가 있으면 기관명에 q가 든 리뷰만 센다. */
  long countAll(@Param("q") String q, @Param("memberId") Long memberId);

  /** FR-REVIEW-02.2 이 기관의 리뷰 수 */
  long count(@Param("agencyId") long agencyId);

  /** FR-REVIEW-02.3 리뷰를 쓴 회원 번호. 리뷰가 없으면 비어 있다. */
  Optional<Long> findOwnerId(@Param("reviewId") long reviewId);

  /** FR-REVIEW-02.3 별점·글·고친 시각만 바꾼다. 바뀐 행 수(리뷰가 없거나 글쓴이가 다르면 0). */
  int update(
      @Param("reviewId") long reviewId,
      @Param("memberId") long memberId,
      @Param("ratingChange") int ratingChange,
      @Param("ratingPayment") int ratingPayment,
      @Param("ratingCommunication") int ratingCommunication,
      @Param("content") String content,
      @Param("updatedAt") java.time.LocalDateTime updatedAt);

  /** FR-REVIEW-02.4 내가 쓴 리뷰 한 줄을 지운다. 지운 행 수(리뷰가 없거나 글쓴이가 다르면 0). */
  int delete(@Param("reviewId") long reviewId, @Param("memberId") long memberId);

  /** FR-REVIEW-03.1 요약용: 리뷰마다 (회원의 지금 회사, 별점 셋). 탈퇴 회원도 포함한다. */
  List<AgencyReviewRatingRow> findRatings(@Param("agencyId") long agencyId);

  /** FR-REVIEW-01.4 기관 코드로 읽는 findRatings. 기관이 없으면 빈 목록. */
  List<AgencyReviewRatingRow> findRatingsByCode(@Param("code") String code);

  /** FR-REVIEW-04.3 회사들의 참가 이력 전부 (공고가 없어도 한 줄, title은 null). */
  List<ParticipationRow> findParticipations(@Param("companyIds") Collection<Long> companyIds);

  /** FR-REVIEW-04.4 이 기관의 개찰 끝난 공고(최신 차수, 취소 제외) 최대 20건. */
  List<ParticipationCandidate> findParticipationCandidates(
      @Param("agencyCode") String agencyCode,
      @Param("companyId") long companyId,
      @Param("now") LocalDateTime now);

  /** FR-REVIEW-04.5 고를 수 있는 공고면 최신 차수의 수요기관 코드. 아니면 비어 있다. */
  Optional<String> findPickableAgencyCode(
      @Param("bidNo") String bidNo,
      @Param("agencyCode") String agencyCode,
      @Param("now") LocalDateTime now);

  /** FR-REVIEW-04.5 회사의 사업자번호. 없으면 비어 있다. */
  Optional<String> findBusinessNo(@Param("companyId") long companyId);

  /** FR-REVIEW-04.5 이 회사의 그 공고 참가 이력 수. */
  long countParticipation(@Param("companyId") long companyId, @Param("bidNo") String bidNo);

  /** FR-REVIEW-04.5 참가 이력 한 줄. (회사, 공고)가 이미 있으면 DuplicateKeyException. */
  void insertParticipation(
      @Param("companyId") long companyId,
      @Param("bidNo") String bidNo,
      @Param("agencyCode") String agencyCode,
      @Param("verifiedAt") LocalDateTime verifiedAt);

  /** FR-REVIEW-02.3 고친 리뷰 한 건 (응답용). */
  AgencyReviewRow findRow(@Param("reviewId") long reviewId);
}
