package com.ssafy.bidalarm.prespec.dto;

import java.time.LocalDateTime;
import java.util.List;

/** 체크리스트 조회 응답. 저장본이 없으면 checklist가 null이다. FR-PRESPEC-02.3 */
public record PreSpecChecklistResponse(String preSpecNo, Checklist checklist) {

  public record Checklist(
      List<Section> sections, List<Citation> citations, String notice, LocalDateTime madeAt) {}

  public record Section(String name, List<String> items) {}

  public record Citation(int n, String title, String location, String url) {}
}
