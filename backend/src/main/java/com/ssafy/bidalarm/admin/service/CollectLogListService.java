package com.ssafy.bidalarm.admin.service;

import com.ssafy.bidalarm.admin.dto.CollectLogListResponse;
import java.util.List;
import org.springframework.stereotype.Service;

/** 수집 이력 목록 (FR-ADMIN-01.2). 빈 껍데기: Green에서 구현한다. */
@Service
public class CollectLogListService {

  public CollectLogListResponse list(String jobType, String status, int page, int size) {
    return new CollectLogListResponse(List.of(), page, size, -1);
  }
}
