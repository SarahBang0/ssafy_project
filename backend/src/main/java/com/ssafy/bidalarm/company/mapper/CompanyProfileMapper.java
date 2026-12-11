package com.ssafy.bidalarm.company.mapper;

import com.ssafy.bidalarm.company.dto.CompanyMemberRow;
import com.ssafy.bidalarm.company.dto.CompanyProfileRow;
import com.ssafy.bidalarm.company.dto.License;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 회사 프로필 조회·저장. FR-USER-03.2·03.4·03.8 */
@Mapper
public interface CompanyProfileMapper {

  CompanyProfileRow findProfile(@Param("companyId") long companyId);

  void updateProfile(
      @Param("companyId") long companyId,
      @Param("name") String name,
      @Param("businessNo") String businessNo,
      @Param("region") String region,
      @Param("industry") String industry,
      @Param("scale") String scale,
      @Param("directProduction") Boolean directProduction,
      @Param("directProductionItems") String directProductionItems);

  /** FR-REVIEW-04.1 */
  String findBusinessNo(@Param("companyId") long companyId);

  int countOtherBusinessNo(
      @Param("companyId") long companyId, @Param("businessNo") String businessNo);

  int deleteBidParticipation(@Param("companyId") long companyId);

  List<License> findLicenses(@Param("companyId") long companyId);

  int deleteLicenses(@Param("companyId") long companyId);

  int insertLicense(
      @Param("companyId") long companyId, @Param("code") String code, @Param("name") String name);

  /** FR-USER-07.2 */
  String findInviteCode(@Param("companyId") long companyId);

  int updateInviteCodeIfAbsent(@Param("companyId") long companyId, @Param("code") String code);

  int updateInviteCode(@Param("companyId") long companyId, @Param("code") String code);

  /** FR-USER-07.19 */
  List<CompanyMemberRow> findActiveMembers(@Param("companyId") long companyId);
}
