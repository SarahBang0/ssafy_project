package com.ssafy.bidalarm.plan.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.JsonNode;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.plan.dto.ChecklistBatchResponse;
import com.ssafy.bidalarm.plan.dto.ChecklistItemResponse;
import com.ssafy.bidalarm.watch.controller.WatchApiTestBase;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** FR-PLAN-06.2 일괄 추가 서비스, DB까지 (케이스 1·2·3·5·8·10). 컨트롤러는 06.3. */
class ChecklistBatchTest extends WatchApiTestBase {

  @Autowired private ChecklistService service;

  private static final AuthMember 김철수 = new AuthMember(KIM, COMPANY_A, "OWNER");
  private static final String ABSENT_BID = "R26BK99999999";
  private static final String ABSENT_PRE_SPEC = "R26BD99999999";

  private JsonNode titles(String json) throws Exception {
    return objectMapper.readTree(json);
  }

  private void 기본항목_넣기(long watchId) {
    insertChecklistItem(watchId, "서류 확인", 1);
    insertChecklistItem(watchId, "제안서", 2);
    insertChecklistItem(watchId, "가격 결정", 3);
    insertChecklistItem(watchId, "투찰", 4);
  }

  private int itemCount(long watchId) {
    return jdbc.queryForObject(
        "SELECT COUNT(*) FROM plan_checklist_item WHERE watch_id = ?", Integer.class, watchId);
  }

  private int checklistCount() {
    return jdbc.queryForObject(
        "SELECT COUNT(*) FROM plan_checklist_item c JOIN watch w ON c.watch_id = w.id"
            + " WHERE w.company_id IN (?, ?)",
        Integer.class,
        COMPANY_A,
        COMPANY_B);
  }

  // 1
  @Test
  @DisplayName("[1] 기본 4개 있는 공고 찜에 3개를 담으면 added 2·skipped 1, 새 항목은 5·6번이고 done=false다")
  void 이미_있는_제목은_빼고_맨_뒤_번호로_담는다() throws Exception {
    // Given 기본 항목 4개(sort 1~4)인 공고 찜
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM);
    기본항목_넣기(watchId);

    // When
    ChecklistBatchResponse response =
        service.addBatchToBid(김철수, MAIN, titles("[\"면허 확인\",\"서류 확인\",\"직접생산확인증명서 준비\"]"));

    // Then
    assertThat(response.added()).isEqualTo(2);
    assertThat(response.skipped()).isEqualTo(1);
    List<ChecklistItemResponse> items = response.items();
    assertThat(items)
        .extracting(ChecklistItemResponse::title)
        .containsExactly("면허 확인", "직접생산확인증명서 준비");
    assertThat(items).extracting(ChecklistItemResponse::sortOrder).containsExactly(5, 6);
    assertThat(items).extracting(ChecklistItemResponse::done).containsOnly(false);
    assertThat(itemCount(watchId)).isEqualTo(6);
  }

  // 2
  @Test
  @DisplayName("[2] 항목이 없는 사전규격 찜에 2개를 담으면 sortOrder는 1·2다")
  void 항목이_없는_사전규격_찜은_1번부터_담는다() throws Exception {
    // Given 항목 0개인 사전규격 찜
    long watchId = insertPreSpecWatch(COMPANY_A, PRE_SPEC, KIM);

    // When
    ChecklistBatchResponse response =
        service.addBatchToPreSpec(김철수, PRE_SPEC, titles("[\"규격 확인\",\"납품 일정 확인\"]"));

    // Then
    assertThat(response.added()).isEqualTo(2);
    assertThat(response.items()).extracting(ChecklistItemResponse::sortOrder).containsExactly(1, 2);
    assertThat(itemCount(watchId)).isEqualTo(2);
  }

  // 3
  @Test
  @DisplayName("[3] 기존 「ABC 확인」이 있어도 「abc 확인」은 대소문자가 달라 넣는다")
  void 대소문자가_다르면_다른_제목으로_넣는다() throws Exception {
    // Given 「ABC 확인」이 이미 있는 찜
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM);
    insertChecklistItem(watchId, "ABC 확인", 1);

    // When
    ChecklistBatchResponse response = service.addBatchToBid(김철수, MAIN, titles("[\"abc 확인\"]"));

    // Then
    assertThat(response.added()).isEqualTo(1);
    assertThat(response.skipped()).isZero();
    assertThat(itemCount(watchId)).isEqualTo(2);
  }

  // 5
  @Test
  @DisplayName("[5] 다른 회사 찜·찜 없는 공고번호·찜 없는 사전규격번호면 WATCH_NOT_FOUND이고 행이 늘지 않는다")
  void 내_회사_찜이_아니면_WATCH_NOT_FOUND다() throws Exception {
    // Given 다른 회사(B)의 공고 찜, 찜 없는 사전규격
    insertBidWatch(COMPANY_B, MAIN, PARK);
    int before = checklistCount();

    // When & Then
    assertNotFound(() -> service.addBatchToBid(김철수, MAIN, titles("[\"가\"]")));
    assertNotFound(() -> service.addBatchToBid(김철수, ABSENT_BID, titles("[\"가\"]")));
    assertNotFound(() -> service.addBatchToPreSpec(김철수, PRE_SPEC, titles("[\"가\"]")));
    assertNotFound(() -> service.addBatchToPreSpec(김철수, ABSENT_PRE_SPEC, titles("[\"가\"]")));
    assertThat(checklistCount()).isEqualTo(before);
  }

  private void assertNotFound(org.assertj.core.api.ThrowableAssert.ThrowingCallable call) {
    assertThatThrownBy(call)
        .isInstanceOfSatisfying(
            BusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.WATCH_NOT_FOUND));
  }

  // 8
  @Test
  @DisplayName("[8] 포기한 찜(gave_up_at 있음)에도 항목이 들어간다")
  void 포기한_찜에도_담긴다() throws Exception {
    // Given 포기한 찜
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM, "NOTICE", "2026-12-01 10:00:00", null);

    // When
    ChecklistBatchResponse response = service.addBatchToBid(김철수, MAIN, titles("[\"면허 확인\"]"));

    // Then
    assertThat(response.added()).isEqualTo(1);
    assertThat(itemCount(watchId)).isEqualTo(1);
  }

  // 10
  @Test
  @DisplayName("[10] 기존 「서류 확인」이 있고 [A, A, 서류 확인]을 담으면 added 1·skipped 2다")
  void 요청_안_중복과_기존_제목을_모두_건너뛴_수로_센다() throws Exception {
    // Given 「서류 확인」이 이미 있는 찜
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM);
    insertChecklistItem(watchId, "서류 확인", 1);

    // When
    ChecklistBatchResponse response =
        service.addBatchToBid(김철수, MAIN, titles("[\"A\",\"A\",\"서류 확인\"]"));

    // Then
    assertThat(response.added()).isEqualTo(1);
    assertThat(response.skipped()).isEqualTo(2);
    assertThat(itemCount(watchId)).isEqualTo(2);
  }
}
