package com.ssafy.bidalarm.notification.mapper;

import com.ssafy.bidalarm.notification.dto.CompanyMember;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 맞춤 새 공고 알림 대상 조회. FR-NOTI-01.6 */
@Mapper
public interface MatchNewBidMapper {

  /** since 이상에 처음 수집된(bid.created_at) 공고번호. */
  List<String> findNewBidNos(@Param("since") LocalDateTime since);

  /** ACTIVE 회원이 있는 회사마다 회원 한 명(가장 작은 id)과, 그 회사의 ACTIVE 회원 전원. */
  List<CompanyMember> findActiveMembers();
}
