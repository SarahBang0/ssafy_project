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

  /** 그 회사의 찜에 달린 항목만 바꾸고 바뀐 행 수를 돌려준다. null인 값은 바꾸지 않는다. FR-PLAN-02.3 */
  int updateItem(
      @Param("itemId") long itemId,
      @Param("companyId") long companyId,
      @Param("title") String title,
      @Param("done") Boolean done);

  /** 그 회사의 찜에 달린 항목 하나를 읽는다. 없음·다른 회사·방금 지워짐이면 null. FR-PLAN-02.3 */
  ChecklistItemResponse findCompanyItem(
      @Param("itemId") long itemId, @Param("companyId") long companyId);

  /** 그 회사의 찜에 달린 항목 하나를 지우고 지운 행 수를 돌려준다. 0이면 없음. FR-PLAN-02.4 */
  int deleteItem(@Param("itemId") long itemId, @Param("companyId") long companyId);

  /** 찜에 기본 항목 4개(서류 확인·제안서·가격 결정·투찰)를 넣는다. FR-PLAN-02.5 */
  void insertDefaultItems(@Param("watchId") long watchId);

  /** 그 회사의 공고 찜 id. 없으면 null. 포기한 찜도 찾는다. FR-PLAN-06.2 */
  Long findWatchIdByBid(@Param("companyId") long companyId, @Param("bidNo") String bidNo);

  /** 그 회사의 사전규격 찜 id. 없으면 null. 포기한 찜도 찾는다. FR-PLAN-06.2 */
  Long findWatchIdByPreSpec(
      @Param("companyId") long companyId, @Param("preSpecNo") String preSpecNo);

  /** 찜에 이미 있는 항목 제목들. FR-PLAN-06.2 */
  List<String> findTitles(@Param("watchId") long watchId);

  /** 그 회사의 찜일 때만 제목들을 맨 뒤부터 차례로 한 문장으로 넣고 넣은 행 수를 돌려준다. FR-PLAN-06.2 */
  int insertItems(
      @Param("watchId") long watchId,
      @Param("companyId") long companyId,
      @Param("titles") List<String> titles);
}
