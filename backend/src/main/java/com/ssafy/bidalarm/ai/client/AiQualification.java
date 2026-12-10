package com.ssafy.bidalarm.ai.client;

import java.util.List;

/** AI 서버 POST /qualification 결과. FR-BID-06.8 */
public record AiQualification(
    List<Item> items, List<AiCitation> citations, String notice, String docNotice) {

  /** 요건 한 줄. status는 AI가 말한 비교 결과다. */
  public record Item(
      String name,
      String requirement,
      String companyValue,
      String status,
      List<Integer> citations) {}
}
