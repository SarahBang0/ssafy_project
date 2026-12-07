package com.ssafy.bidalarm.prespec.mapper;

import com.ssafy.bidalarm.prespec.dto.PreSpecChecklistRow;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface PreSpecChecklistMapper {

  /** 사전규격번호로 체크리스트 저장본을 읽는다. FR-PRESPEC-02.3 */
  Optional<PreSpecChecklistRow> findByNo(@Param("preSpecNo") String preSpecNo);
}
