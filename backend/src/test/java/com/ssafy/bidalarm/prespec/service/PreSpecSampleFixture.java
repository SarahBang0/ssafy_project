package com.ssafy.bidalarm.prespec.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.client.G2bPreSpec;
import com.ssafy.bidalarm.global.client.G2bPreSpecPage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** docs/samples 의 실제 응답으로 가짜 Client 응답(G2bPreSpecPage)을 만든다. */
final class PreSpecSampleFixture {

  private static final Path SAMPLE =
      Path.of(
          "..", "docs", "samples", "prespec", "getPublicPrcureThngInfoServc__20260907-day.json");

  private PreSpecSampleFixture() {}

  /** 샘플 10건을 한 쪽으로 돌려준다. */
  static G2bPreSpecPage samplePage() {
    try {
      JsonNode items =
          new ObjectMapper()
              .readTree(Files.readString(SAMPLE, StandardCharsets.UTF_8))
              .path("response")
              .path("body")
              .path("items");
      List<G2bPreSpec> list = new ArrayList<>();
      for (JsonNode item : items) {
        Map<String, String> fields = new LinkedHashMap<>();
        item.fields()
            .forEachRemaining(
                e -> fields.put(e.getKey(), e.getValue().isNull() ? null : e.getValue().asText()));
        list.add(new G2bPreSpec(fields, item.toString()));
      }
      return new G2bPreSpecPage("00", list.size(), 1, 999, list);
    } catch (IOException e) {
      throw new IllegalStateException(e);
    }
  }

  /** 샘플의 사전규격번호들 (테스트가 지울 행을 이 번호로만 고르려고). */
  static List<String> numbers() {
    return samplePage().items().stream().map(i -> i.fields().get("bfSpecRgstNo")).toList();
  }
}
