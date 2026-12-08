package com.ssafy.bidalarm.bid.mapper;

import com.ssafy.bidalarm.bid.domain.LicenseLimitRow;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface BidLimitReadMapper {

  /** 지역 제한 이름을 limit_no 순으로. NULL 이름도 그대로. FR-BID-06.3 */
  List<String> findRegionNames(@Param("bidNo") String bidNo, @Param("bidOrd") String bidOrd);

  /** 면허 제한 행을 group_no, limit_no 순으로. FR-BID-06.3 */
  List<LicenseLimitRow> findLicenseLimits(
      @Param("bidNo") String bidNo, @Param("bidOrd") String bidOrd);
}
