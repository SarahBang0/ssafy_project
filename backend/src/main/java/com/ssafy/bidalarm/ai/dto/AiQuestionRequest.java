package com.ssafy.bidalarm.ai.dto;

/** 질문 접수 요청. FR-AI-01.7 */
public record AiQuestionRequest(String targetType, String targetNo, String question) {}
