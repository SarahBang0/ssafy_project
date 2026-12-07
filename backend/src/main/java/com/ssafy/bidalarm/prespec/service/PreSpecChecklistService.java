package com.ssafy.bidalarm.prespec.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.ai.mapper.AiQuestionMapper;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.prespec.dto.PreSpecChecklistCreateResult;
import com.ssafy.bidalarm.prespec.dto.PreSpecChecklistResponse;
import com.ssafy.bidalarm.prespec.dto.PreSpecChecklistRow;
import com.ssafy.bidalarm.prespec.mapper.PreSpecChecklistMapper;
import java.time.Clock;
import org.springframework.stereotype.Service;

/** 사전규격 체크리스트 저장본 조회. FR-PRESPEC-02.3 */
@Service
public class PreSpecChecklistService {

  private final PreSpecFinder finder;
  private final PreSpecChecklistMapper mapper;
  private final ObjectMapper objectMapper;
  private final AiQuestionMapper aiQuestionMapper;
  private final Clock clock;

  public PreSpecChecklistService(
      PreSpecFinder finder,
      PreSpecChecklistMapper mapper,
      ObjectMapper objectMapper,
      AiQuestionMapper aiQuestionMapper,
      Clock clock) {
    this.finder = finder;
    this.mapper = mapper;
    this.objectMapper = objectMapper;
    this.aiQuestionMapper = aiQuestionMapper;
    this.clock = clock;
  }

  /** 만들기. FR-PRESPEC-02.4 (껍데기) */
  public PreSpecChecklistCreateResult create(AuthMember member, String preSpecNo) {
    throw new UnsupportedOperationException("FR-PRESPEC-02.4 미구현");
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
