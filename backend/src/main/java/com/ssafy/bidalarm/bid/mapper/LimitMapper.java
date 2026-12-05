package com.ssafy.bidalarm.bid.mapper;

import com.ssafy.bidalarm.bid.domain.CleanedLicenseLimit;
import com.ssafy.bidalarm.bid.domain.CleanedRegionLimit;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface LimitMapper {

  /** 공고번호들의 저장된 지역 행. collected_at·id는 읽지 않는다. FR-DATA-07.4 */
  List<CleanedRegionLimit> findRegions(@Param("bidNos") List<String> bidNos);

  /** 공고번호들의 저장된 면허 행. collected_at·id는 읽지 않는다. FR-DATA-07.4 */
  List<CleanedLicenseLimit> findLicenses(@Param("bidNos") List<String> bidNos);

  void deleteRegions(@Param("bidNo") String bidNo, @Param("bidOrd") String bidOrd);

  void deleteLicenses(@Param("bidNo") String bidNo, @Param("bidOrd") String bidOrd);

  void insertRegions(
      @Param("rows") List<CleanedRegionLimit> rows,
      @Param("collectedAt") LocalDateTime collectedAt);

  void insertLicenses(
      @Param("rows") List<CleanedLicenseLimit> rows,
      @Param("collectedAt") LocalDateTime collectedAt);
}
