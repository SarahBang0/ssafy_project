package com.ssafy.bidalarm.ai.dto;

import java.time.LocalDateTime;

/** 답한 시점의 대상 기준 시각. canceled는 사전규격이면 null. FR-AI-01.8 */
public record AiTargetSnapshot(LocalDateTime collectedAt, Boolean canceled) {}
