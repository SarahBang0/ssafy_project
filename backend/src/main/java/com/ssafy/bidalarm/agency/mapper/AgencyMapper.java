package com.ssafy.bidalarm.agency.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface AgencyMapper {

  /** 코드가 없을 때만 (코드, 이름) 한 행을 넣는다. 이미 있으면 아무것도 바꾸지 않는다. FR-REVIEW-01.1 */
  void insertIfAbsent(@Param("code") String code, @Param("name") String name);
}
