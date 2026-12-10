package com.ssafy.bidalarm.ai.dto;

import java.time.LocalDateTime;

/** ai_question 한 행 (결과 조회용). FR-AI-01.9 */
public record AiQuestionRow(
    Long id,
    Long memberId,
    String targetType,
    String targetNo,
    String question,
    String task,
    String status,
    String answerJson,
    String errorCode,
    Boolean canceled,
    LocalDateTime collectedAt,
    LocalDateTime createdAt,
    LocalDateTime finishedAt) {}
