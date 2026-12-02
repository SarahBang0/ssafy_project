package com.ssafy.bidalarm.prespec.mapper;

import com.ssafy.bidalarm.prespec.domain.CleanedPreSpec;
import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface PreSpecMapper {

  void upsert(
      @Param("preSpec") CleanedPreSpec preSpec, @Param("collectedAt") LocalDateTime collectedAt);
}
