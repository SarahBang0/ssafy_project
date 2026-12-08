package com.ssafy.bidalarm.watch.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.mapper.MemberMapper;
import com.ssafy.bidalarm.plan.dto.ChecklistBatchResponse;
import com.ssafy.bidalarm.plan.service.ChecklistService;
import org.springframework.stereotype.Service;

/** 찜 체크리스트에 항목 여러 개 담기. 탈퇴 회원 검사(401)를 먼저 하고 ChecklistService에 넘긴다. FR-PLAN-06.3 */
@Service
public class WatchChecklistService {

  private final MemberMapper memberMapper;
  private final ChecklistService checklistService;

  public WatchChecklistService(MemberMapper memberMapper, ChecklistService checklistService) {
    this.memberMapper = memberMapper;
    this.checklistService = checklistService;
  }

  public ChecklistBatchResponse addToBid(AuthMember authMember, String bidNo, JsonNode titles) {
    requireActive(authMember);
    return checklistService.addBatchToBid(authMember, bidNo, titles);
  }

  public ChecklistBatchResponse addToPreSpec(
      AuthMember authMember, String preSpecNo, JsonNode titles) {
    requireActive(authMember);
    return checklistService.addBatchToPreSpec(authMember, preSpecNo, titles);
  }

  /** 탈퇴한 회원의 남은 Access는 401. */
  private void requireActive(AuthMember authMember) {
    if (memberMapper.findActiveInfoById(authMember.memberId()) == null) {
      throw new BusinessException(ErrorCode.UNAUTHORIZED);
    }
  }
}
