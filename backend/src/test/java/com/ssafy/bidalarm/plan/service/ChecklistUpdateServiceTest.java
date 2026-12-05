package com.ssafy.bidalarm.plan.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.plan.dto.ChecklistUpdateRequest;
import com.ssafy.bidalarm.plan.mapper.ChecklistMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * FR-PLAN-02.3 [5] 입력 400이 404보다 먼저라 매퍼를 부르지 않는다, [9] 수정 뒤 다시 읽었을 때 항목이 없으면 404. 수정과 다시 읽기 사이의
 * 끼어들기는 API로 만들 수 없어 매퍼를 목으로 둔 서비스 단위 테스트로 본다.
 */
@ExtendWith(MockitoExtension.class)
class ChecklistUpdateServiceTest {

  private static final AuthMember MEMBER = new AuthMember(9101L, 9001L, "OWNER");
  private static final long ITEM_ID = 77L;

  @Mock ChecklistMapper mapper;

  private ChecklistUpdateRequest request(String json) throws Exception {
    return ChecklistUpdateRequest.of(new ObjectMapper().readTree(json));
  }

  // 5
  @Test
  @DisplayName("[5] 본문이 {}이면 400 INVALID_INPUT을 던지고 매퍼를 한 번도 부르지 않는다")
  void 빈_본문이면_매퍼를_부르지_않고_INVALID_INPUT이다() throws Exception {
    // Given 없는 itemId와 빈 본문
    ChecklistService service = new ChecklistService(mapper);

    // When & Then
    assertThatThrownBy(() -> service.update(MEMBER, ITEM_ID, request("{}")))
        .isInstanceOfSatisfying(
            BusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.INVALID_INPUT));
    verifyNoInteractions(mapper);
  }

  // 9
  @Test
  @DisplayName("[9] 수정 뒤 다시 읽은 항목이 없으면(그 사이 지워짐) 200 data null이 아니라 404 WATCH_NOT_FOUND를 던진다")
  void 수정_뒤_다시_읽은_항목이_없으면_WATCH_NOT_FOUND다() throws Exception {
    // Given 다시 읽으면 없음. 수정 메서드의 반환값에는 기대지 않는다
    lenient().when(mapper.updateItem(anyLong(), anyLong(), any(), any())).thenReturn(1);
    when(mapper.findCompanyItem(anyLong(), anyLong())).thenReturn(null);
    ChecklistService service = new ChecklistService(mapper);

    // When & Then
    assertThatThrownBy(() -> service.update(MEMBER, ITEM_ID, request("{\"done\":true}")))
        .isInstanceOfSatisfying(
            BusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.WATCH_NOT_FOUND));
  }
}
