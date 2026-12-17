package com.ssafy.bidalarm.member.mapper;

import com.ssafy.bidalarm.member.dto.GeneratedId;
import com.ssafy.bidalarm.member.dto.MemberInfo;
import com.ssafy.bidalarm.member.dto.MemberRow;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 로그인용 회원 조회·Refresh 저장. FR-USER-02.2 */
@Mapper
public interface MemberMapper {

  /** 이메일로 회원과 회사명을 찾는다. 없으면 null. */
  MemberRow findByEmail(@Param("email") String email);

  /** ACTIVE 회원의 내 정보(회사명 포함). 없거나 INACTIVE면 null. FR-USER-05.1 */
  MemberInfo findActiveInfoById(@Param("id") long id);

  /** ACTIVE 회원의 이름만 바꾼다. 바뀐 행 수(그사이 탈퇴했으면 0). FR-USER-05.2 */
  int updateName(@Param("id") long id, @Param("name") String name);

  /** ACTIVE 회원의 비밀번호 해시. 없거나 INACTIVE면 null. FR-USER-05.3 */
  String findActivePasswordHashById(@Param("id") long id);

  /** ACTIVE 회원의 이메일. 없거나 INACTIVE면 null. 비밀번호 없는 회원 구분용. FR-USER-10.5 */
  String findActiveEmailById(@Param("id") long id);

  /** ACTIVE 회원의 종류(PERSONAL/COMPANY). 없거나 INACTIVE면 null. FR-USER-07.1 */
  String findActiveMemberTypeById(@Param("id") long id);

  /** ACTIVE 회원의 비밀번호 해시만 바꾼다. 바뀐 행 수(그사이 탈퇴했으면 0). FR-USER-05.3 */
  int updatePasswordHash(@Param("id") long id, @Param("passwordHash") String passwordHash);

  /** ACTIVE 회원을 INACTIVE로 바꾼다. 바뀐 행 수(그사이 탈퇴했으면 0). FR-USER-05.5 */
  int updateStatusInactive(@Param("id") long id, @Param("withdrawnOn") LocalDate withdrawnOn);

  /** 내가 OWNER이고 같은 회사에 role MEMBER·ACTIVE 회원이 있는지. FR-USER-07.5 */
  boolean existsOtherActiveMemberOfOwner(@Param("id") long id);

  /** 지울 회원 id(id 오름차순). INACTIVE·withdrawn_on이 withdrawnUntil 이전(같은 날 포함)·이메일에 @. FR-USER-09.3 */
  List<Long> findPurgeableIds(@Param("withdrawnUntil") LocalDate withdrawnUntil);

  /** 같은 조건을 넣어 이메일·이름·해시를 지운다. 바뀐 행 수(이미 지웠으면 0). FR-USER-09.3 */
  int purge(@Param("id") long id, @Param("withdrawnUntil") LocalDate withdrawnUntil);

  /** 회원이 한 명 이상이고 모두 이미 지운 회원인 회사의 회사명·사업자번호를 지운다. 바뀐 행 수. FR-USER-09.4 */
  int purgeCompanies();

  /** 회원의 탈퇴한 날짜. 없거나 NULL이면 null. FR-USER-10.2 */
  LocalDate findWithdrawnOnById(@Param("id") long id);

  /** 상태와 상관없이 같은 이메일의 회원이 있는지. FR-USER-01.2 */
  boolean existsByEmail(@Param("email") String email);

  void insertRefreshToken(
      @Param("memberId") long memberId,
      @Param("tokenHash") String tokenHash,
      @Param("expiresAt") LocalDateTime expiresAt,
      @Param("createdAt") LocalDateTime createdAt);

  /** 회원의 Refresh 행 전체 삭제. FR-USER-05.4 */
  void deleteRefreshTokensByMember(@Param("memberId") long memberId);

  /** 만료 전(expires_at이 now보다 뒤)인 Refresh 해시의 회원과 회사명. 없으면 null. FR-USER-02.4 */
  MemberRow findByValidRefreshHash(
      @Param("tokenHash") String tokenHash, @Param("now") LocalDateTime now);

  /** 만료 전인 Refresh 행의 created_at. 없으면 null. FR-USER-02.14 (껍데기: XML 미구현) */
  LocalDateTime findValidRefreshCreatedAt(
      @Param("tokenHash") String tokenHash, @Param("now") LocalDateTime now);

  /** 만료 전인 Refresh 행의 expires_at만 바꾼다. 바뀐 행 수. FR-USER-02.14 (껍데기: XML 미구현) */
  int extendRefreshToken(
      @Param("tokenHash") String tokenHash,
      @Param("newExpiresAt") LocalDateTime newExpiresAt,
      @Param("now") LocalDateTime now);

  /** 해당 해시의 Refresh 행 삭제(만료 무관, 없으면 무시). FR-USER-02.5 */
  void deleteRefreshToken(@Param("tokenHash") String tokenHash);

  /** 회사 행 추가 (이름만). 생성 id는 generated.id. FR-USER-01.3 */
  void insertCompany(@Param("name") String name, @Param("generated") GeneratedId generated);

  /** 초대 코드로 회사 id 찾기. 그 회사의 대표(OWNER)가 ACTIVE일 때만. 없으면 null. FR-USER-07.4 */
  Long findCompanyIdByInviteCode(@Param("code") String code);

  /** 회사 이름. FR-USER-07.4 */
  String findCompanyName(@Param("companyId") long companyId);

  /** 역할·가입 종류를 지정해 회원 행 추가 (ACTIVE). 생성 id는 generated.id. FR-USER-07.4 */
  void insertMemberWithRole(
      @Param("companyId") long companyId,
      @Param("email") String email,
      @Param("passwordHash") String passwordHash,
      @Param("name") String name,
      @Param("role") String role,
      @Param("memberType") String memberType,
      @Param("generated") GeneratedId generated);

  /** 대표(OWNER)·ACTIVE 회원 행 추가. 생성 id는 generated.id. FR-USER-01.3 */
  void insertMember(
      @Param("companyId") long companyId,
      @Param("email") String email,
      @Param("passwordHash") String passwordHash,
      @Param("name") String name,
      @Param("generated") GeneratedId generated);
}
