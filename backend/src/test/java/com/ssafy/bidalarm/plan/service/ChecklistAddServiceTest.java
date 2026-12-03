package com.ssafy.bidalarm.plan.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.plan.dto.ChecklistAddRequest;
import com.ssafy.bidalarm.plan.dto.ChecklistItemInsert;
import com.ssafy.bidalarm.plan.mapper.ChecklistMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * FR-PLAN-02.2 [6] 제목 검사가 찜 확인보다 먼저라 매퍼를 부르지 않는다, [9] 저장 0행(그 사이 찜 해제)이면 404. 조회와 저장 사이의 끼어들기는 API로
 * 만들 수 없어 매퍼를 목으로 둔 서비스 단위 테스트로 본다.
 */
@ExtendWith(MockitoExtension.class)
class ChecklistAddServiceTest {

  private static final AuthMember MEMBER = new AuthMember(9101L, 9001L, "OWNER");
  private static final long WATCH_ID = 77L;

  @Mock ChecklistMapper mapper;

  private ChecklistAddRequest request(String json) throws Exception {
    return ChecklistAddRequest.of(new ObjectMapper().readTree(json));
  }

  // 6
  @Test
  @DisplayName("[6] 제목이 비었으면 400 INVALID_INPUT을 던지고 매퍼를 한 번도 부르지 않는다")
  void 빈_제목이면_매퍼를_부르지_않고_INVALID_INPUT이다() throws Exception {
    // Given 빈 제목
    ChecklistService service = new ChecklistService(mapper);

    // When & Then
    assertThatThrownBy(() -> service.add(MEMBER, WATCH_ID, request("{\"title\":\"\"}")))
        .isInstanceOfSatisfying(
            BusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.INVALID_INPUT));
    verifyNoInteractions(mapper);
  }

  // 9
  @Test
  @DisplayName("[9] 저장이 0행이면(그 사이 찜이 해제됨) 500이 아니라 404 WATCH_NOT_FOUND를 던진다")
  void 저장이_0행이면_WATCH_NOT_FOUND다() throws Exception {
    // Given 저장이 0행을 돌려줌
    when(mapper.insertItem(any(ChecklistItemInsert.class))).thenReturn(0);
    ChecklistService service = new ChecklistService(mapper);

    // When & Then
    assertThatThrownBy(() -> service.add(MEMBER, WATCH_ID, request("{\"title\":\"서류 확인\"}")))
        .isInstanceOfSatisfying(
            BusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.WATCH_NOT_FOUND));
  }

  // 9
  @Test
  @DisplayName("[9] 저장 직후 다시 읽기 전에 찜이 해제되면 201 data null이 아니라 404 WATCH_NOT_FOUND를 던진다")
  void 저장_뒤_다시_읽은_항목이_없으면_WATCH_NOT_FOUND다() throws Exception {
    // Given 저장은 1행인데 다시 읽으면 없음 (찜 해제가 항목까지 지움)
    when(mapper.insertItem(any(ChecklistItemInsert.class))).thenReturn(1);
    when(mapper.findItem(anyLong())).thenReturn(null);
    ChecklistService service = new ChecklistService(mapper);

    // When & Then
    assertThatThrownBy(() -> service.add(MEMBER, WATCH_ID, request("{\"title\":\"서류 확인\"}")))
        .isInstanceOfSatisfying(
            BusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.WATCH_NOT_FOUND));
  }
}
