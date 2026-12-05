package com.ssafy.bidalarm.bid.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.client.G2bBidNotice;
import com.ssafy.bidalarm.global.client.G2bBidPage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** docs/samples 의 실제 응답으로 가짜 Client 응답(G2bBidPage)을 만든다. */
final class BidSampleFixture {

  private static final Path SAMPLE =
      Path.of("..", "docs", "samples", "bid", "getBidPblancListInfoServc__20261016-day.json");

  private BidSampleFixture() {}

  /** 샘플 10건(취소공고 R26BK01766517 002 포함)을 한 쪽으로 돌려준다. */
  static G2bBidPage samplePage() {
    try {
      JsonNode items =
          new ObjectMapper()
              .readTree(Files.readString(SAMPLE, StandardCharsets.UTF_8))
              .path("response")
              .path("body")
              .path("items");
      List<G2bBidNotice> list = new ArrayList<>();
      for (JsonNode item : items) {
        Map<String, String> fields = new LinkedHashMap<>();
        item.fields()
            .forEachRemaining(
                e -> fields.put(e.getKey(), e.getValue().isNull() ? null : e.getValue().asText()));
        list.add(new G2bBidNotice(fields, item.toString()));
      }
      return new G2bBidPage("00", list.size(), 1, 999, list);
    } catch (IOException e) {
      throw new IllegalStateException(e);
    }
  }

  static G2bBidPage emptyPage() {
    return new G2bBidPage("00", 0, 1, 999, List.of());
  }
}
