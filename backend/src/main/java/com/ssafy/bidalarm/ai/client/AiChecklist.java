package com.ssafy.bidalarm.ai.client;

import java.util.List;

/** AI 서버 POST /checklist의 정상 응답. FR-PRESPEC-02.5 */
public record AiChecklist(
    List<Section> sections, List<AiCitation> citations, String notice, String docNotice) {

  public record Section(String name, List<String> items) {}
}
