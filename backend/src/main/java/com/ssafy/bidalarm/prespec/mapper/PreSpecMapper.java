package com.ssafy.bidalarm.prespec.mapper;

import com.ssafy.bidalarm.prespec.domain.CleanedPreSpec;
import java.time.LocalDateTime;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface PreSpecMapper {

  /** 사전규격번호로 정제 칼럼을 한 행 읽는다 (raw_json은 NULL). FR-DATA-05.6 */
  Optional<CleanedPreSpec> findCleanedByNo(@Param("preSpecNo") String preSpecNo);

  /** 사전규격번호로 한 행을 raw_json까지 읽는다. FR-PRESPEC-01.1 */
  Optional<CleanedPreSpec> findByNo(@Param("preSpecNo") String preSpecNo);

  void upsert(
      @Param("preSpec") CleanedPreSpec preSpec, @Param("collectedAt") LocalDateTime collectedAt);
}
