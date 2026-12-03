package com.ssafy.bidalarm.plan.mapper;

import com.ssafy.bidalarm.plan.dto.ChecklistItemInsert;
import com.ssafy.bidalarm.plan.dto.ChecklistItemResponse;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 체크리스트 조회. FR-PLAN-02.1 */
@Mapper
public interface ChecklistMapper {

  /** 그 회사의 찜이 있는지. 포기한 찜도 있는 것으로 본다. */
  boolean existsWatch(@Param("watchId") long watchId, @Param("companyId") long companyId);

  /** 찜의 항목을 sort_order, id 오름차순으로 돌려준다. */
  List<ChecklistItemResponse> findItems(@Param("watchId") long watchId);

  /** 그 회사의 찜일 때만 항목을 맨 뒤에 넣고 바뀐 행 수를 돌려준다. 0이면 찜이 없다. FR-PLAN-02.2 */
  int insertItem(ChecklistItemInsert item);

  /** 항목 하나를 id로 읽는다. FR-PLAN-02.2 */
  ChecklistItemResponse findItem(@Param("itemId") long itemId);
}
