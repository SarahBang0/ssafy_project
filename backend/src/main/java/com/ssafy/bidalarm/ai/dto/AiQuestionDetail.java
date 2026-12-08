package com.ssafy.bidalarm.ai.dto;

import com.ssafy.bidalarm.ai.client.AiChecklist;
import com.ssafy.bidalarm.ai.client.AiCitation;
import com.ssafy.bidalarm.ai.client.AiQualification;
import java.time.LocalDateTime;
import java.util.List;

/** 질문 결과 조회 응답. DONE이 아니면 답 쪽 칸은 null. FR-AI-01.9 */
public record AiQuestionDetail(
    long questionId,
    String targetType,
    String targetNo,
    String question,
    String status,
    String task,
    String answer,
    List<AiChecklist.Section> sections,
    List<AiQualification.Item> items,
    List<AiCitation> citations,
    String notice,
    String docNotice,
    Boolean canceled,
    String errorCode,
    String errorMessage,
    LocalDateTime collectedAt,
    LocalDateTime createdAt,
    LocalDateTime answeredAt) {}
