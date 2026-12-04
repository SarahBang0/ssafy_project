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
}
