package com.ssafy.bidalarm.plan.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.plan.dto.ChecklistBatchResponse;
import com.ssafy.bidalarm.plan.mapper.ChecklistMapper;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** FR-PLAN-06.2 일괄 추가 서비스, 매퍼를 목으로 둔 단위 테스트 (케이스 4·6·7·9). */
@ExtendWith(MockitoExtension.class)
class ChecklistBatchServiceTest {

  private static final AuthMember MEMBER = new AuthMember(9101L, 9001L, "OWNER");
  private static final String BID_NO = "R26BK01736987";
  private static final long WATCH_ID = 77L;

  @Mock ChecklistMapper mapper;

  private JsonNode titles(String json) throws Exception {
    return new ObjectMapper().readTree(json);
  }

  // 4
  @Test
  @DisplayName("[4] 요청 제목이 모두 이미 있으면 added 0, items 빈 목록이고 저장(insertItems)을 부르지 않는다")
  void 기존_제목만_담으면_저장을_부르지_않고_added가_0이다() throws Exception {
    // Given 찜을 찾았고 요청한 제목이 모두 그 찜에 이미 있음
    when(mapper.findWatchIdByBid(MEMBER.companyId(), BID_NO)).thenReturn(WATCH_ID);
    when(mapper.findTitles(WATCH_ID)).thenReturn(List.of("서류 확인", "투찰"));
    ChecklistService service = new ChecklistService(mapper);

    // When
    ChecklistBatchResponse response =
        service.addBatchToBid(MEMBER, BID_NO, titles("[\"서류 확인\",\"투찰\"]"));

    // Then
    assertThat(response.added()).isZero();
    assertThat(response.skipped()).isEqualTo(2);
    assertThat(response.items()).isEmpty();
    verify(mapper, never()).insertItems(anyLong(), anyLong(), anyList());
  }

  // 6
  @Test
  @DisplayName("[6] titles가 빈 배열이면 INVALID_INPUT을 던지고 매퍼를 한 번도 부르지 않는다")
  void 빈_목록이면_매퍼를_부르지_않고_INVALID_INPUT이다() throws Exception {
    // Given 빈 배열
    ChecklistService service = new ChecklistService(mapper);

    // When & Then
    assertThatThrownBy(() -> service.addBatchToBid(MEMBER, BID_NO, titles("[]")))
        .isInstanceOfSatisfying(
            BusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.INVALID_INPUT));
    verifyNoInteractions(mapper);
  }

  // 7
  @Test
  @DisplayName("[7] 찜은 찾았는데 저장이 0행이면(그 사이 찜 해제) WATCH_NOT_FOUND를 던진다")
  void 저장이_0행이면_WATCH_NOT_FOUND다() throws Exception {
    // Given 찜은 찾았지만 저장이 0을 돌려줌
    when(mapper.findWatchIdByBid(MEMBER.companyId(), BID_NO)).thenReturn(WATCH_ID);
    when(mapper.findTitles(WATCH_ID)).thenReturn(List.of());
    when(mapper.insertItems(anyLong(), anyLong(), anyList())).thenReturn(0);
    ChecklistService service = new ChecklistService(mapper);

    // When & Then
    assertThatThrownBy(() -> service.addBatchToBid(MEMBER, BID_NO, titles("[\"면허 확인\"]")))
        .isInstanceOfSatisfying(
            BusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.WATCH_NOT_FOUND));
  }

  // 9
  @Test
  @DisplayName("[9] 제목 3개를 담으면 저장(insertItems)을 정확히 한 번 부른다")
  void 여러_개를_담아도_저장은_한_번이다() throws Exception {
    // Given 찜을 찾았고 기존 제목 없음
    when(mapper.findWatchIdByBid(MEMBER.companyId(), BID_NO)).thenReturn(WATCH_ID);
    when(mapper.findTitles(WATCH_ID)).thenReturn(List.of());
    when(mapper.insertItems(anyLong(), anyLong(), anyList())).thenReturn(3);
    ChecklistService service = new ChecklistService(mapper);

    // When
    service.addBatchToBid(MEMBER, BID_NO, titles("[\"가\",\"나\",\"다\"]"));

    // Then 세 제목을 요청 순서대로 한 번에
    verify(mapper, times(1)).insertItems(WATCH_ID, MEMBER.companyId(), List.of("가", "나", "다"));
  }
}
