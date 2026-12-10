package com.ssafy.bidalarm.prespec.mapper;

import com.ssafy.bidalarm.prespec.dto.PreSpecChecklistRow;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface PreSpecChecklistMapper {

  /** 사전규격번호로 체크리스트 저장본을 읽는다. FR-PRESPEC-02.3 */
  Optional<PreSpecChecklistRow> findByNo(@Param("preSpecNo") String preSpecNo);

  /** 저장본을 덮어쓴다(없으면 넣는다). FR-PRESPEC-02.5 */
  void upsert(
      @Param("preSpecNo") String preSpecNo,
      @Param("resultJson") String resultJson,
      @Param("madeAt") java.time.LocalDateTime madeAt);
}
