package com.ssafy.bidalarm.bid.mapper;

import java.time.LocalDateTime;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface CollectLogMapper {

  /** job_type=BID, status=SUCCESS 중 range_end 최댓값. 없으면 empty. FR-BID-01.1 */
  Optional<LocalDateTime> findLastBidSuccessEnd();
}
