package com.ssafy.bidalarm.company.mapper;

import com.ssafy.bidalarm.company.dto.CompanyProfileRow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 회사 프로필 조회. FR-USER-03.2 */
@Mapper
public interface CompanyProfileMapper {

  CompanyProfileRow findProfile(@Param("companyId") long companyId);
}
