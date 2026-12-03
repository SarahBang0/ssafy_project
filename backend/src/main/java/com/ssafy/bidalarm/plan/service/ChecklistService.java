package com.ssafy.bidalarm.plan.service;

import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.plan.dto.ChecklistAddRequest;
import com.ssafy.bidalarm.plan.dto.ChecklistItemResponse;
import com.ssafy.bidalarm.plan.dto.ChecklistResponse;
import com.ssafy.bidalarm.plan.mapper.ChecklistMapper;
import org.springframework.stereotype.Service;

/** 체크리스트 조회. FR-PLAN-02.1 */
@Service
public class ChecklistService {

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
    throw new UnsupportedOperationException("FR-PLAN-02.2 미구현");
  }
}
