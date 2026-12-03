package com.ssafy.bidalarm.plan.service;

import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.plan.dto.ChecklistAddRequest;
import com.ssafy.bidalarm.plan.dto.ChecklistItemInsert;
import com.ssafy.bidalarm.plan.dto.ChecklistItemResponse;
import com.ssafy.bidalarm.plan.dto.ChecklistResponse;
import com.ssafy.bidalarm.plan.dto.ChecklistUpdateRequest;
import com.ssafy.bidalarm.plan.mapper.ChecklistMapper;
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

  /** 항목 수정. FR-PLAN-02.3 */
  public ChecklistItemResponse update(
      AuthMember authMember, long itemId, ChecklistUpdateRequest request) {
    throw new UnsupportedOperationException("FR-PLAN-02.3 미구현");
  }

  /** 제목 검사·정리(찜 확인보다 먼저). 비거나 100자(코드포인트) 초과면 400. */
  private String cleanTitle(ChecklistAddRequest request) {
    if (request == null || !request.hasTextTitle()) {
      throw new BusinessException(ErrorCode.INVALID_INPUT);
    }
    String cleaned = request.text().strip();
    if (cleaned.isEmpty() || cleaned.codePointCount(0, cleaned.length()) > MAX_TITLE_LENGTH) {
      throw new BusinessException(ErrorCode.INVALID_INPUT);
    }
    return cleaned;
  }
}
