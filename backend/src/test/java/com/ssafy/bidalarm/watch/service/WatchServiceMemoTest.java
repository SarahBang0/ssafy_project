package com.ssafy.bidalarm.watch.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.plan.mapper.ChecklistMapper;
import com.ssafy.bidalarm.watch.domain.WatchRef;
import com.ssafy.bidalarm.watch.dto.WatchMemoRequest;
import com.ssafy.bidalarm.watch.mapper.WatchMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * FR-WATCH-01.2 [15] (#304 약속) 메모를 고치는 도중 찜이 해제되어 수정이 0행이면 404 WATCH_NOT_FOUND. 조회와 수정 사이의 끼어들기는
 * API로 만들 수 없어 매퍼를 목으로 둔 서비스 단위 테스트로 본다.
 */
@ExtendWith(MockitoExtension.class)
class WatchServiceMemoTest {

  private static final AuthMember MEMBER = new AuthMember(9101L, 9001L, "OWNER");
  private static final long WATCH_ID = 77L;

  @Mock WatchMapper mapper;
  @Mock ChecklistMapper checklistMapper;
  @Mock PlatformTransactionManager transactionManager;

  private WatchMemoRequest memo(String text) throws Exception {
    return WatchMemoRequest.of(new ObjectMapper().readTree("{\"memo\":\"" + text + "\"}"));
  }

  // 15
  @Test
  @DisplayName("[15] 공고 찜 메모 수정이 0행이면(조회 뒤 해제됨) 404 WATCH_NOT_FOUND를 던진다")
  void 공고_찜_메모_수정이_0행이면_WATCH_NOT_FOUND다() throws Exception {
    // Given 조회는 찜을 돌려주지만 수정은 0행 (그 사이 해제됨)
    when(mapper.findByCompanyAndBidNo(9001L, "R26BK01736987"))
        .thenReturn(new WatchRef(WATCH_ID, "NOTICE"));
    when(mapper.updateMemo(eq(WATCH_ID), anyLong(), any())).thenReturn(0);
    WatchService service = new WatchService(mapper, checklistMapper, transactionManager);

    // When & Then
    assertThatThrownBy(() -> service.updateBidMemo(MEMBER, "R26BK01736987", memo("메모")))
        .isInstanceOfSatisfying(
            BusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.WATCH_NOT_FOUND));
  }

  // 15
  @Test
  @DisplayName("[15] 사전규격 찜 메모 수정이 0행이면(조회 뒤 해제됨) 404 WATCH_NOT_FOUND를 던진다")
  void 사전규격_찜_메모_수정이_0행이면_WATCH_NOT_FOUND다() throws Exception {
    // Given 조회는 찜을 돌려주지만 수정은 0행 (그 사이 해제됨)
    when(mapper.findByCompanyAndPreSpecNo(9001L, "R26BD00271700"))
        .thenReturn(new WatchRef(WATCH_ID, "PRE_SPEC"));
    when(mapper.updateMemo(eq(WATCH_ID), anyLong(), any())).thenReturn(0);
    WatchService service = new WatchService(mapper, checklistMapper, transactionManager);

    // When & Then
    assertThatThrownBy(() -> service.updatePreSpecMemo(MEMBER, "R26BD00271700", memo("메모")))
        .isInstanceOfSatisfying(
            BusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.WATCH_NOT_FOUND));
  }
}
