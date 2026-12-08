package com.ssafy.bidalarm.plan.service;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;

/** 담을 제목 목록 정리·검증 결과. FR-PLAN-06.1 (껍데기) */
public record ChecklistTitleBatch(List<String> titles, int skippedInRequest) {

  public static ChecklistTitleBatch from(JsonNode titlesNode) {
    throw new UnsupportedOperationException();
  }
}
