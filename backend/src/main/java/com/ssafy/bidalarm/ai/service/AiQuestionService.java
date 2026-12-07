package com.ssafy.bidalarm.ai.service;

import com.ssafy.bidalarm.ai.dto.AiQuestionCreated;
import com.ssafy.bidalarm.ai.dto.AiQuestionDetail;
import com.ssafy.bidalarm.ai.dto.AiQuestionInsert;
import com.ssafy.bidalarm.ai.dto.AiQuestionRequest;
import com.ssafy.bidalarm.ai.mapper.AiQuestionMapper;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 질문 접수. 확인 순서 401 → 400 → 404 → 429, 회원 행을 잠가 한 줄로 세운다. FR-AI-01.7 */
@Service
public class AiQuestionService {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final int QUESTION_MAX = 500;
  private static final int TARGET_NO_MAX = 40;

  private final AiQuestionMapper aiQuestionMapper;
  private final Clock clock;

  public AiQuestionService(AiQuestionMapper aiQuestionMapper, Clock clock) {
    this.aiQuestionMapper = aiQuestionMapper;
    this.clock = clock;
  }

  @Transactional
  public AiQuestionCreated create(AuthMember member, AiQuestionRequest request) {
    long memberId = member.memberId();
    aiQuestionMapper
        .lockActiveMember(memberId)
        .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));

    if (request == null) {
      throw new BusinessException(ErrorCode.INVALID_INPUT);
    }
    String question = request.question() == null ? "" : request.question().strip();
    int length = question.codePointCount(0, question.length());
    if (length < 1 || length > QUESTION_MAX) {
      throw new BusinessException(ErrorCode.INVALID_INPUT, "질문은 1~500자로 써 주세요");
    }
    String type = request.targetType();
    boolean isBid = "BID".equals(type);
    if (!isBid && !"PRE_SPEC".equals(type)) {
      throw new BusinessException(ErrorCode.INVALID_INPUT, "대상 종류가 올바르지 않아요");
    }
    String no = request.targetNo();
    if (no == null || no.isEmpty() || no.codePointCount(0, no.length()) > TARGET_NO_MAX) {
      throw new BusinessException(ErrorCode.INVALID_INPUT, "대상 번호가 올바르지 않아요");
    }

    if (isBid) {
      if (!aiQuestionMapper.existsBid(no)) {
        throw new BusinessException(ErrorCode.BID_NOT_FOUND);
      }
    } else if (!aiQuestionMapper.existsPreSpec(no)) {
      throw new BusinessException(ErrorCode.PRE_SPEC_NOT_FOUND);
    }

    aiQuestionMapper
        .findInProgressId(memberId)
        .ifPresent(
            id -> {
              throw new BusinessException(
                  ErrorCode.AI_QUESTION_IN_PROGRESS, Map.<String, Object>of("questionId", id));
            });

    LocalDateTime now = LocalDateTime.now(clock.withZone(KST)).truncatedTo(ChronoUnit.SECONDS);
    AiQuestionInsert insert = new AiQuestionInsert(memberId, type, no, question, now);
    aiQuestionMapper.insert(insert);
    return new AiQuestionCreated(insert.getId(), "PENDING");
  }

  /** FR-AI-01.9 결과 조회. 빈 껍데기. */
  public AiQuestionDetail get(AuthMember member, long questionId) {
    throw new UnsupportedOperationException("FR-AI-01.9 미구현");
  }
}
