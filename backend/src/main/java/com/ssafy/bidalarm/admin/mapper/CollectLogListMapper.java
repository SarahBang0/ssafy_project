package com.ssafy.bidalarm.admin.mapper;

import com.ssafy.bidalarm.admin.domain.CollectLogRow;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 수집 이력 목록 조회 (FR-ADMIN-01.2). jobType·status가 null이면 거르지 않는다. */
@Mapper
public interface CollectLogListMapper {

  List<CollectLogRow> findPage(
      @Param("jobType") String jobType,
      @Param("status") String status,
      @Param("limit") int limit,
      @Param("offset") long offset);

  long count(@Param("jobType") String jobType, @Param("status") String status);
}
