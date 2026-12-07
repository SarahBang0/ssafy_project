package com.ssafy.bidalarm.prespec.dto;

import com.ssafy.bidalarm.ai.dto.AiQuestionCreated;

/** 체크리스트 만들기 결과. 둘 중 하나만 채워진다: accepted면 202, saved면 200. FR-PRESPEC-02.4 */
public record PreSpecChecklistCreateResult(
    AiQuestionCreated accepted, PreSpecChecklistResponse saved) {}
