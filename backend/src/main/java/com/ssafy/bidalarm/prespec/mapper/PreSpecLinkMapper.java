package com.ssafy.bidalarm.prespec.mapper;

import com.ssafy.bidalarm.prespec.domain.FirstNoticedAt;
import com.ssafy.bidalarm.prespec.domain.LinkTarget;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 찜한 사전규격 행에 본공고 번호를 채우는 쿼리. FR-DATA-10.2 */
@Mapper
public interface PreSpecLinkMapper {

  /** pre_spec_no가 있고 bid_no가 비어 있는 찜 행과 그 사전규격의 bid_notice_nos. */
  List<LinkTarget> findTargets();

  /** bid_notice의 000 행이 있는 번호의 공고일시. */
  List<FirstNoticedAt> findFirstNoticedAt(@Param("bidNos") List<String> bidNos);

  /** 그 회사가 그 공고를 이미 찜했는지 (0 또는 1 이상). */
  int countWatch(@Param("companyId") long companyId, @Param("bidNo") String bidNo);

  /** bid_no를 채우고 status가 PRE_SPEC이면 NOTICE로. 바뀐 행 수. */
  int link(@Param("watchId") long watchId, @Param("bidNo") String bidNo);
}
