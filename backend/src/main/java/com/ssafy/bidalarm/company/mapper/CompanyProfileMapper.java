package com.ssafy.bidalarm.company.mapper;

import com.ssafy.bidalarm.company.dto.CompanyProfileRow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 회사 프로필 조회·저장. FR-USER-03.2·03.4 */
@Mapper
public interface CompanyProfileMapper {

  CompanyProfileRow findProfile(@Param("companyId") long companyId);

  void updateProfile(
      @Param("companyId") long companyId,
      @Param("name") String name,
      @Param("businessNo") String businessNo,
      @Param("region") String region,
      @Param("industry") String industry);
}
