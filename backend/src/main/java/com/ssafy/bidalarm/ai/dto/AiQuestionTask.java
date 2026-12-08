package com.ssafy.bidalarm.ai.dto;

/** 작업자가 가져간 PENDING 질문 한 건. FR-AI-01.8 */
public record AiQuestionTask(
    long id, String targetType, String targetNo, String question, String task, long memberId) {}
