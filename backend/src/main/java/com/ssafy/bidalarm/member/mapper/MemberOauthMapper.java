package com.ssafy.bidalarm.member.mapper;

import com.ssafy.bidalarm.member.dto.MemberRow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 회원과 구글 계정의 연결 조회. FR-USER-10.2 */
@Mapper
public interface MemberOauthMapper {

  /** 구글 sub로 이어진 회원(상태 무관)과 회사명. 없으면 null. */
  MemberRow findMemberByGoogleSub(@Param("sub") String sub);

  /** 그 회원에 이어진 구글 계정이 있는지. */
  boolean existsGoogleByMemberId(@Param("memberId") long memberId);

  /** 그 회원에 이어진 provider 하나(없으면 null). FR-USER-10.11 */
  String findProviderByMemberId(@Param("memberId") long memberId);

  /** 그 구글 sub가 이미 이어져 있는지 (가입 전 미리 조회). FR-USER-10.3 */
  boolean existsByGoogleSub(@Param("sub") String sub);

  /** 회원에 구글 계정을 잇는다. FR-USER-10.3 */
  void insertGoogle(@Param("memberId") long memberId, @Param("sub") String sub);

  /** 회원이 ACTIVE일 때만 구글 계정을 잇는다. 넣은 행 수(0 또는 1). FR-USER-10.4 */
  int insertGoogleIfActive(@Param("memberId") long memberId, @Param("sub") String sub);

  /** 회원의 연결 행을 지운다. FR-USER-10.3 */
  void deleteByMember(@Param("memberId") long memberId);

  /** 네이버 id로 이어진 회원(상태 무관)과 회사명. 없으면 null. FR-USER-10.12 */
  MemberRow findMemberByNaverId(@Param("id") String id);

  /** 그 회원에 이어진 네이버 계정이 있는지. FR-USER-10.12 */
  boolean existsNaverByMemberId(@Param("memberId") long memberId);

  /** 그 네이버 id가 이미 이어져 있는지 (가입 전 미리 조회). FR-USER-10.13 */
  boolean existsByNaverId(@Param("id") String id);

  /** 회원에 네이버 계정을 잇는다. FR-USER-10.13 */
  void insertNaver(@Param("memberId") long memberId, @Param("id") String id);

  /** 회원이 ACTIVE일 때만 네이버 계정을 잇는다. 넣은 행 수(0 또는 1). FR-USER-10.14 */
  int insertNaverIfActive(@Param("memberId") long memberId, @Param("id") String id);
}
