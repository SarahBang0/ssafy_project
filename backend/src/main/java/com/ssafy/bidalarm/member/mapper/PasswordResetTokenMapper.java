package com.ssafy.bidalarm.member.mapper;

import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 비밀번호 재설정 토큰 저장·조회. FR-USER-08.1 */
@Mapper
public interface PasswordResetTokenMapper {

  /** 그 회원의 행이 reissuableBefore 이하로 발급된 것일 때만 새 해시·시각으로 고친다. 고친 행 수(행이 없거나 아직 60초 전이면 0). */
  int update(
      @Param("memberId") long memberId,
      @Param("tokenHash") String tokenHash,
      @Param("expiresAt") LocalDateTime expiresAt,
      @Param("createdAt") LocalDateTime createdAt,
      @Param("reissuableBefore") LocalDateTime reissuableBefore);

  /** 그 회원의 재설정 토큰 행을 지운다(없으면 무시). FR-USER-09.3 */
  void deleteByMember(@Param("memberId") long memberId);

  /** 해시가 같은 행을 지운다. */
  int deleteByHash(@Param("tokenHash") String tokenHash);

  /** 행을 새로 넣는다. 같은 회원 행이 이미 있으면 중복 키 예외. */
  void insert(
      @Param("memberId") long memberId,
      @Param("tokenHash") String tokenHash,
      @Param("expiresAt") LocalDateTime expiresAt,
      @Param("createdAt") LocalDateTime createdAt);

  /** 해시가 같고 만료 전(expires_at 이 now 보다 뒤)인 행의 회원 id. 없으면 null. */
  Long findMemberIdByValidHash(
      @Param("tokenHash") String tokenHash, @Param("now") LocalDateTime now);

  /** 그 회원의 마지막 발급 시각(created_at). 없으면 null. */
  LocalDateTime findCreatedAtByMemberId(@Param("memberId") long memberId);
}
