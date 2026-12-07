package com.ssafy.bidalarm.prespec.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.prespec.dto.PreSpecChecklistResponse;
import com.ssafy.bidalarm.prespec.mapper.PreSpecChecklistMapper;
import org.springframework.stereotype.Service;

/** 사전규격 체크리스트 저장본 조회. FR-PRESPEC-02.3 */
@Service
public class PreSpecChecklistService {

  private final PreSpecFinder finder;
  private final PreSpecChecklistMapper mapper;
  private final ObjectMapper objectMapper;

  public PreSpecChecklistService(
      PreSpecFinder finder, PreSpecChecklistMapper mapper, ObjectMapper objectMapper) {
    this.finder = finder;
    this.mapper = mapper;
    this.objectMapper = objectMapper;
  }

  public PreSpecChecklistResponse get(String preSpecNo) {
    throw new UnsupportedOperationException();
  }
}
