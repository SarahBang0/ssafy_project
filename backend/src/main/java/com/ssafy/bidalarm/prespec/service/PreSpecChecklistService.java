package com.ssafy.bidalarm.prespec.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.prespec.dto.PreSpecChecklistResponse;
import com.ssafy.bidalarm.prespec.dto.PreSpecChecklistRow;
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
    String dbNo = finder.find(preSpecNo).preSpecNo();
    PreSpecChecklistResponse.Checklist checklist =
        mapper.findByNo(dbNo).map(this::toChecklist).orElse(null);
    return new PreSpecChecklistResponse(dbNo, checklist);
  }

  private PreSpecChecklistResponse.Checklist toChecklist(PreSpecChecklistRow row) {
    try {
      PreSpecChecklistResponse.Checklist saved =
          objectMapper.readValue(row.resultJson(), PreSpecChecklistResponse.Checklist.class);
      return new PreSpecChecklistResponse.Checklist(
          saved.sections(), saved.citations(), saved.notice(), row.madeAt());
    } catch (JsonProcessingException e) {
      throw new IllegalStateException("저장된 체크리스트 JSON을 읽을 수 없습니다.", e);
    }
  }
}
