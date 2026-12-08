package com.ssafy.bidalarm.plan.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** 담을 제목 목록 정리·검증 결과. FR-PLAN-06.1 */
public record ChecklistTitleBatch(List<String> titles, int skippedInRequest) {

  private static final int MAX_COUNT = 20;
  private static final int MAX_TITLE_LENGTH = 100;

  public static ChecklistTitleBatch from(JsonNode titlesNode) {
    if (titlesNode == null || !titlesNode.isArray()) {
      throw new BusinessException(ErrorCode.INVALID_INPUT);
    }
    if (titlesNode.isEmpty() || titlesNode.size() > MAX_COUNT) {
      throw new BusinessException(ErrorCode.INVALID_INPUT);
    }
    for (JsonNode element : titlesNode) {
      if (!element.isTextual()) {
        throw new BusinessException(ErrorCode.INVALID_INPUT);
      }
    }
    Set<String> unique = new LinkedHashSet<>();
    int skipped = 0;
    for (JsonNode element : titlesNode) {
      String cleaned = element.asText().strip();
      if (cleaned.isEmpty() || cleaned.codePointCount(0, cleaned.length()) > MAX_TITLE_LENGTH) {
        throw new BusinessException(ErrorCode.INVALID_INPUT);
      }
      if (!unique.add(cleaned)) {
        skipped++;
      }
    }
    return new ChecklistTitleBatch(List.copyOf(unique), skipped);
  }
}
