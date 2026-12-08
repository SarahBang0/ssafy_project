package com.ssafy.bidalarm.bid.mapper;

import com.ssafy.bidalarm.bid.domain.FirstNoticeRaw;
import com.ssafy.bidalarm.bid.domain.PreSpecRegistered;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 「사전규격 ○일 먼저 공개」 값을 만들 재료 읽기. FR-DATA-10.1 */
@Mapper
public interface PreSpecLeadMapper {

  /** 그 공고의 최초 차수(000) 행의 raw_json·noticed_at. 000 행이 없으면 null. */
  FirstNoticeRaw findFirstNotice(@Param("bidNo") String bidNo);

  /** 사전규격번호의 등록일시. 그 번호가 pre_spec에 없으면 null. */
  PreSpecRegistered findPreSpec(@Param("preSpecNo") String preSpecNo);
}
