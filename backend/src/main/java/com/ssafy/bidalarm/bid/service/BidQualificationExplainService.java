package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.ai.dto.AiQuestionCreated;
import com.ssafy.bidalarm.ai.dto.AiQuestionInsert;
import com.ssafy.bidalarm.ai.mapper.AiQuestionMapper;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 공고 참가 자격 설명 AI 질문 접수. FR-BID-06.7 */
@Service
public class BidQualificationExplainService {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String FIXED_QUESTION = "이 공고의 참가 자격을 우리 회사 정보와 비교해 근거와 함께 설명해 줘.";

  private final BidNoticeFinder finder;
  private final AiQuestionMapper aiQuestionMapper;
  private final Clock clock;

  public BidQualificationExplainService(
      BidNoticeFinder finder, AiQuestionMapper aiQuestionMapper, Clock clock) {
    this.finder = finder;
    this.aiQuestionMapper = aiQuestionMapper;
    this.clock = clock;
  }

  /** 확인 순서 401 → 400 → 404 → 429 → 접수(202). */
  @Transactional
  public AiQuestionCreated explain(long memberId, String bidNo) {
    aiQuestionMapper
        .lockActiveMember(memberId)
        .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));

    String dbNo = finder.find(bidNo).getBidNo();

    aiQuestionMapper
        .findInProgressId(memberId)
        .ifPresent(
            id -> {
              throw new BusinessException(
                  ErrorCode.AI_QUESTION_IN_PROGRESS, Map.<String, Object>of("questionId", id));
            });

    LocalDateTime now = LocalDateTime.now(clock.withZone(KST)).truncatedTo(ChronoUnit.SECONDS);
    AiQuestionInsert insert =
        new AiQuestionInsert(memberId, "BID", dbNo, FIXED_QUESTION, now, "QUALIFICATION");
    aiQuestionMapper.insert(insert);
    return new AiQuestionCreated(insert.getId(), "PENDING");
  }
}
