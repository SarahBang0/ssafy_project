package com.ssafy.bidalarm.ai.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.ai.client.AiAnswer;
import com.ssafy.bidalarm.ai.client.AiChecklist;
import com.ssafy.bidalarm.ai.client.AiQualification;
import com.ssafy.bidalarm.ai.dto.AiQuestionCreated;
import com.ssafy.bidalarm.ai.dto.AiQuestionDetail;
import com.ssafy.bidalarm.ai.dto.AiQuestionInsert;
import com.ssafy.bidalarm.ai.dto.AiQuestionRequest;
import com.ssafy.bidalarm.ai.dto.AiQuestionRow;
import com.ssafy.bidalarm.ai.mapper.AiQuestionMapper;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 질문 접수. 확인 순서 401 → 400 → 404 → 429, 회원 행을 잠가 한 줄로 세운다. FR-AI-01.7 */
@Service
public class AiQuestionService {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final int QUESTION_MAX = 500;
  private static final int TARGET_NO_MAX = 40;

  private static final Logger log = LoggerFactory.getLogger(AiQuestionService.class);
  private static final ObjectMapper JSON = new ObjectMapper();
  private static final Duration RETENTION = Duration.ofHours(168);
  private static final String AI_FAILED_MESSAGE = "답을 만들지 못했어요. 다시 물어봐 주세요";
  private static final Map<String, String> ERROR_MESSAGES =
      Map.of(
          "AI_TIMEOUT", "답을 만드는 데 너무 오래 걸렸어요. 다시 물어봐 주세요",
          "AI_UNAVAILABLE", "지금 AI를 쓸 수 없어요. 잠시 뒤 다시 물어봐 주세요",
          "AI_FAILED", AI_FAILED_MESSAGE,
          "TARGET_NOT_FOUND", "공고나 사전규격을 찾을 수 없어요",
          "SERVER_RESTARTED", "서버가 다시 켜져 답을 만들지 못했어요. 다시 물어봐 주세요");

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

  /** FR-AI-01.9 결과 조회. 확인 순서 401 → 404(없음·남의 것·168시간 지남). */
  public AiQuestionDetail get(AuthMember member, long questionId) {
    aiQuestionMapper
        .findActiveMemberId(member.memberId())
        .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));

    AiQuestionRow row =
        aiQuestionMapper
            .findById(questionId)
            .filter(r -> r.memberId() == member.memberId())
            .filter(
                r ->
                    Duration.between(r.createdAt(), LocalDateTime.now(clock.withZone(KST)))
                            .compareTo(RETENTION)
                        < 0)
            .orElseThrow(() -> new BusinessException(ErrorCode.AI_QUESTION_NOT_FOUND));

    String status = row.status();
    if ("DONE".equals(status)) {
      if ("CHECKLIST".equals(row.task())) {
        AiChecklist checklist = parseChecklist(row.id(), row.answerJson());
        return new AiQuestionDetail(
            row.id(),
            row.targetType(),
            row.targetNo(),
            row.question(),
            status,
            row.task(),
            null,
            checklist.sections(),
            null,
            checklist.citations(),
            checklist.notice(),
            checklist.docNotice(),
            row.canceled(),
            null,
            null,
            row.collectedAt(),
            row.createdAt(),
            row.finishedAt());
      }
      if ("QUALIFICATION".equals(row.task())) {
        AiQualification q = parseQualification(row.id(), row.answerJson());
        return new AiQuestionDetail(
            row.id(),
            row.targetType(),
            row.targetNo(),
            row.question(),
            status,
            row.task(),
            null,
            null,
            q.items(),
            q.citations(),
            q.notice(),
            q.docNotice(),
            row.canceled(),
            null,
            null,
            row.collectedAt(),
            row.createdAt(),
            row.finishedAt());
      }
      AiAnswer answer = parseAnswer(row.id(), row.answerJson());
      return new AiQuestionDetail(
          row.id(),
          row.targetType(),
          row.targetNo(),
          row.question(),
          status,
          row.task(),
          answer.answer(),
          null,
          null,
          answer.citations(),
          answer.notice(),
          answer.docNotice(),
          row.canceled(),
          null,
          null,
          row.collectedAt(),
          row.createdAt(),
          row.finishedAt());
    }
    String errorCode = "FAILED".equals(status) ? row.errorCode() : null;
    return new AiQuestionDetail(
        row.id(),
        row.targetType(),
        row.targetNo(),
        row.question(),
        status,
        row.task(),
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        errorCode,
        errorCode == null ? null : ERROR_MESSAGES.getOrDefault(errorCode, AI_FAILED_MESSAGE),
        null,
        row.createdAt(),
        null);
  }

  private AiChecklist parseChecklist(long id, String json) {
    try {
      return JSON.readValue(json, AiChecklist.class);
    } catch (Exception e) {
      log.error("AI 질문 {}번의 answer_json을 읽지 못했어요", id);
      throw new IllegalStateException("answer_json 파싱 실패");
    }
  }

  private AiQualification parseQualification(long id, String json) {
    try {
      return JSON.readValue(json, AiQualification.class);
    } catch (Exception e) {
      log.error("AI 질문 {}번의 answer_json을 읽지 못했어요", id);
      throw new IllegalStateException("answer_json 파싱 실패");
    }
  }

  private AiAnswer parseAnswer(long id, String json) {
    try {
      return JSON.readValue(json, AiAnswer.class);
    } catch (Exception e) {
      log.error("AI 질문 {}번의 answer_json을 읽지 못했어요", id);
      throw new IllegalStateException("answer_json 파싱 실패");
    }
  }
}
