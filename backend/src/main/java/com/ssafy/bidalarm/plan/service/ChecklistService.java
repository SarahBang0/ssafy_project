package com.ssafy.bidalarm.plan.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.plan.dto.ChecklistAddRequest;
import com.ssafy.bidalarm.plan.dto.ChecklistBatchResponse;
import com.ssafy.bidalarm.plan.dto.ChecklistItemInsert;
import com.ssafy.bidalarm.plan.dto.ChecklistItemResponse;
import com.ssafy.bidalarm.plan.dto.ChecklistResponse;
import com.ssafy.bidalarm.plan.dto.ChecklistUpdateRequest;
import com.ssafy.bidalarm.plan.mapper.ChecklistMapper;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;

/** 체크리스트 조회. FR-PLAN-02.1 */
@Service
public class ChecklistService {

  private static final int MAX_TITLE_LENGTH = 100;

  private final ChecklistMapper checklistMapper;

  public ChecklistService(ChecklistMapper checklistMapper) {
    this.checklistMapper = checklistMapper;
  }

  public ChecklistResponse list(AuthMember authMember, long watchId) {
    if (!checklistMapper.existsWatch(watchId, authMember.companyId())) {
      throw new BusinessException(ErrorCode.WATCH_NOT_FOUND);
    }
    return new ChecklistResponse(checklistMapper.findItems(watchId));
  }

  /** 항목 추가. FR-PLAN-02.2 */
  public ChecklistItemResponse add(
      AuthMember authMember, long watchId, ChecklistAddRequest request) {
    String title = cleanTitle(request);
    ChecklistItemInsert insert = new ChecklistItemInsert(watchId, authMember.companyId(), title);
    // 조회와 저장 사이에 해제됐으면 0행이다.
    if (checklistMapper.insertItem(insert) == 0) {
      throw new BusinessException(ErrorCode.WATCH_NOT_FOUND);
    }
    // 저장 직후 찜이 해제되면 항목도 함께 지워져 없다.
    ChecklistItemResponse saved = checklistMapper.findItem(insert.getId());
    if (saved == null) {
      throw new BusinessException(ErrorCode.WATCH_NOT_FOUND);
    }
    return saved;
  }

  /** 공고 찜에 항목 여러 개 추가. FR-PLAN-06.2 */
  public ChecklistBatchResponse addBatchToBid(AuthMember member, String bidNo, JsonNode titles) {
    ChecklistTitleBatch batch = ChecklistTitleBatch.from(titles);
    Long watchId = checklistMapper.findWatchIdByBid(member.companyId(), bidNo);
    return addBatch(member, watchId, batch);
  }

  /** 사전규격 찜에 항목 여러 개 추가. FR-PLAN-06.2 */
  public ChecklistBatchResponse addBatchToPreSpec(
      AuthMember member, String preSpecNo, JsonNode titles) {
    ChecklistTitleBatch batch = ChecklistTitleBatch.from(titles);
    Long watchId = checklistMapper.findWatchIdByPreSpec(member.companyId(), preSpecNo);
    return addBatch(member, watchId, batch);
  }

  private ChecklistBatchResponse addBatch(
      AuthMember member, Long watchId, ChecklistTitleBatch batch) {
    if (watchId == null) {
      throw new BusinessException(ErrorCode.WATCH_NOT_FOUND);
    }
    Set<String> existing = new HashSet<>(checklistMapper.findTitles(watchId));
    List<String> toAdd = batch.titles().stream().filter(t -> !existing.contains(t)).toList();
    int skipped = batch.skippedInRequest() + (batch.titles().size() - toAdd.size());
    if (toAdd.isEmpty()) {
      return new ChecklistBatchResponse(0, skipped, List.of());
    }
    if (checklistMapper.insertItems(watchId, member.companyId(), toAdd) == 0) {
      throw new BusinessException(ErrorCode.WATCH_NOT_FOUND);
    }
    // 방금 넣은 제목만 새 항목이다 (기존 제목은 toAdd에서 빠졌다). findItems가 sort_order 순이라 넣은 순서가 된다.
    Set<String> added = new HashSet<>(toAdd);
    List<ChecklistItemResponse> items =
        checklistMapper.findItems(watchId).stream()
            .filter(item -> added.contains(item.title()))
            .toList();
    return new ChecklistBatchResponse(toAdd.size(), skipped, items);
  }

  /** 항목 수정. FR-PLAN-02.3 */
  public ChecklistItemResponse update(
      AuthMember authMember, long itemId, ChecklistUpdateRequest request) {
    // 입력 검사가 먼저다 (400이면 DB를 부르지 않는다). 보내지 않은 값은 null이라 바뀌지 않는다
    if (request == null || !request.hasValidFields()) {
      throw new BusinessException(ErrorCode.INVALID_INPUT);
    }
    String title = request.title() == null ? null : cleanTitle(request.title());
    Boolean done = request.done();
    checklistMapper.updateItem(itemId, authMember.companyId(), title, done);
    // 없는 항목·다른 회사·방금 지워진 항목은 모두 다시 읽으면 없다
    ChecklistItemResponse saved = checklistMapper.findCompanyItem(itemId, authMember.companyId());
    if (saved == null) {
      throw new BusinessException(ErrorCode.WATCH_NOT_FOUND);
    }
    return saved;
  }

  /** 항목 삭제. FR-PLAN-02.4 */
  public void delete(AuthMember authMember, long itemId) {
    if (checklistMapper.deleteItem(itemId, authMember.companyId()) == 0) {
      throw new BusinessException(ErrorCode.WATCH_NOT_FOUND);
    }
  }

  /** 제목 검사·정리(찜 확인보다 먼저). 비거나 100자(코드포인트) 초과면 400. */
  private String cleanTitle(ChecklistAddRequest request) {
    if (request == null || !request.hasTextTitle()) {
      throw new BusinessException(ErrorCode.INVALID_INPUT);
    }
    return cleanTitle(request.text());
  }

  private String cleanTitle(String raw) {
    String cleaned = raw.strip();
    if (cleaned.isEmpty() || cleaned.codePointCount(0, cleaned.length()) > MAX_TITLE_LENGTH) {
      throw new BusinessException(ErrorCode.INVALID_INPUT);
    }
    return cleaned;
  }
}
