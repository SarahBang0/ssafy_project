package com.ssafy.bidalarm.prespec.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.ai.dto.AiQuestionCreated;
import com.ssafy.bidalarm.ai.dto.AiQuestionInsert;
import com.ssafy.bidalarm.ai.mapper.AiQuestionMapper;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.prespec.dto.PreSpecChecklistCreateResult;
import com.ssafy.bidalarm.prespec.dto.PreSpecChecklistResponse;
import com.ssafy.bidalarm.prespec.dto.PreSpecChecklistRow;
import com.ssafy.bidalarm.prespec.mapper.PreSpecChecklistMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 사전규격 체크리스트 저장본 조회(FR-PRESPEC-02.3)와 만들기 접수(FR-PRESPEC-02.4). */
@Service
public class PreSpecChecklistService {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String FIXED_QUESTION = "이 사업 제안 준비에 필요한 제출 서류, 투입 인력, 수행 실적을 체크리스트로 정리해 줘.";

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

  /** 만들기. 확인 순서 401 → 400 → 404 → 저장본(200) → 429 → 접수(202). FR-PRESPEC-02.4 */
  @Transactional
  public PreSpecChecklistCreateResult create(AuthMember member, String preSpecNo) {
    long memberId = member.memberId();
    aiQuestionMapper
        .lockActiveMember(memberId)
        .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));

    String dbNo = finder.find(preSpecNo).preSpecNo();
    PreSpecChecklistResponse saved = load(dbNo);
    if (saved.checklist() != null) {
      return new PreSpecChecklistCreateResult(null, saved);
    }

    aiQuestionMapper
        .findInProgressId(memberId)
        .ifPresent(
            id -> {
              throw new BusinessException(
                  ErrorCode.AI_QUESTION_IN_PROGRESS, Map.<String, Object>of("questionId", id));
            });

    LocalDateTime now = LocalDateTime.now(clock.withZone(KST)).truncatedTo(ChronoUnit.SECONDS);
    AiQuestionInsert insert =
        new AiQuestionInsert(memberId, "PRE_SPEC", dbNo, FIXED_QUESTION, now, "CHECKLIST");
    aiQuestionMapper.insert(insert);
    return new PreSpecChecklistCreateResult(new AiQuestionCreated(insert.getId(), "PENDING"), null);
  }

  public PreSpecChecklistResponse get(String preSpecNo) {
    return load(finder.find(preSpecNo).preSpecNo());
  }

  private PreSpecChecklistResponse load(String dbNo) {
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
