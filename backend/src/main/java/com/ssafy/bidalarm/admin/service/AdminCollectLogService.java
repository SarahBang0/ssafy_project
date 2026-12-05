package com.ssafy.bidalarm.admin.service;

import com.ssafy.bidalarm.admin.dto.CollectLogListRequest;
import com.ssafy.bidalarm.admin.dto.CollectLogListResponse;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.dto.MemberInfo;
import com.ssafy.bidalarm.member.mapper.MemberMapper;
import java.util.Set;
import org.springframework.stereotype.Service;

/** 관리자 확인 + 값 검사 후 수집 이력 목록 (FR-ADMIN-01.3). */
@Service
public class AdminCollectLogService {

  private static final int DEFAULT_PAGE = 1;
  private static final int DEFAULT_SIZE = 20;
  private static final int MAX_SIZE = 100;
  private static final Set<String> JOB_TYPES = Set.of("BID", "PRE_SPEC", "BID_LIMIT");
  private static final Set<String> STATUSES = Set.of("RUNNING", "SUCCESS", "FAILED");

  private final MemberMapper memberMapper;
  private final CollectLogListService listService;

  public AdminCollectLogService(MemberMapper memberMapper, CollectLogListService listService) {
    this.memberMapper = memberMapper;
    this.listService = listService;
  }

  public CollectLogListResponse list(long memberId, CollectLogListRequest request) {
    MemberInfo member = memberMapper.findActiveInfoById(memberId);
    if (member == null) {
      throw new BusinessException(ErrorCode.UNAUTHORIZED);
    }
    if (!member.admin()) {
      throw new BusinessException(ErrorCode.FORBIDDEN, "관리자만 볼 수 있어요");
    }
    int page = request.page() == null ? DEFAULT_PAGE : request.page();
    int size = request.size() == null ? DEFAULT_SIZE : request.size();
    if (page < 1 || size < 1 || size > MAX_SIZE) {
      throw new BusinessException(ErrorCode.INVALID_INPUT);
    }
    String jobType = oneOf(request.jobType(), JOB_TYPES);
    String status = oneOf(request.status(), STATUSES);
    return listService.list(jobType, status, page, size);
  }

  private static String oneOf(String value, Set<String> allowed) {
    if (value == null || value.isEmpty()) {
      return null;
    }
    if (!allowed.contains(value)) {
      throw new BusinessException(ErrorCode.INVALID_INPUT);
    }
    return value;
  }
}
