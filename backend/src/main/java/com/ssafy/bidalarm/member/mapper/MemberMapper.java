package com.ssafy.bidalarm.member.mapper;

import com.ssafy.bidalarm.member.dto.MemberRow;
import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 로그인용 회원 조회·Refresh 저장. FR-USER-02.2 */
@Mapper
public interface MemberMapper {

  /** 이메일로 회원과 회사명을 찾는다. 없으면 null. */
  MemberRow findByEmail(@Param("email") String email);

  void insertRefreshToken(
      @Param("memberId") long memberId,
      @Param("tokenHash") String tokenHash,
      @Param("expiresAt") LocalDateTime expiresAt);
}
