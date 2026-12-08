package com.ssafy.bidalarm.follow.mapper;

import com.ssafy.bidalarm.follow.dto.CompanyCardRow;
import com.ssafy.bidalarm.follow.dto.CompanyFollowerItem;
import com.ssafy.bidalarm.follow.dto.CompanyPostItem;
import com.ssafy.bidalarm.follow.dto.CompanyReviewRow;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 회사 팔로우 저장·조회. FR-FOLLOW-01.1 */
@Mapper
public interface FollowMapper {

  int insert(
      @Param("memberId") long memberId,
      @Param("companyId") long companyId,
      @Param("createdAt") LocalDateTime createdAt);

  int delete(@Param("memberId") long memberId, @Param("companyId") long companyId);

  boolean exists(@Param("memberId") long memberId, @Param("companyId") long companyId);

  /** 이 회사를 팔로우한 ACTIVE 회원들이 속한 서로 다른 회사 수 (FR-FOLLOW-01.8). */
  int countActiveFollowers(@Param("companyId") long companyId);

  /** 이 회사의 ACTIVE 회원들이 팔로우한 서로 다른 회사 수 (FR-FOLLOW-01.8). */
  int countActiveFollowing(@Param("companyId") long companyId);

  boolean hasActiveMember(@Param("companyId") long companyId);

  /** 회사 카드용 회사 행. 없으면 null (FR-FOLLOW-01.9). */
  CompanyCardRow findCardRow(@Param("companyId") long companyId);

  /** 면허 이름, company_license.id 오름차순 (FR-FOLLOW-01.9). */
  List<String> findLicenseNames(@Param("companyId") long companyId);

  /** 그 회사 ACTIVE 회원이 쓴 글, 최신순 (FR-FOLLOW-01.10). */
  List<CompanyPostItem> findCompanyPosts(
      @Param("companyId") long companyId, @Param("limit") int limit, @Param("offset") long offset);

  long countCompanyPosts(@Param("companyId") long companyId);

  /** 그 회사 ACTIVE 회원이 쓴 기관 리뷰, 최신순 (FR-FOLLOW-01.11). */
  List<CompanyReviewRow> findCompanyReviews(
      @Param("companyId") long companyId, @Param("limit") int limit, @Param("offset") long offset);

  long countCompanyReviews(@Param("companyId") long companyId);

  /** 이 회사를 팔로우한 ACTIVE 회원들의 회사 단위 줄 (FR-FOLLOW-01.12). sort는 RECENT·OLDEST·NAME. */
  List<CompanyFollowerItem> findCompanyFollowers(
      @Param("companyId") long companyId,
      @Param("viewerMemberId") Long viewerMemberId,
      @Param("sort") String sort,
      @Param("limit") int limit,
      @Param("offset") long offset);

  /** 내가 팔로우한 회사 줄 (FR-FOLLOW-01.13). sort는 RECENT·OLDEST·NAME. */
  List<CompanyFollowerItem> findMyFollowing(
      @Param("memberId") long memberId,
      @Param("sort") String sort,
      @Param("limit") int limit,
      @Param("offset") long offset);

  long countMyFollowing(@Param("memberId") long memberId);
}
