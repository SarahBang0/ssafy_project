package com.ssafy.bidalarm.prespec.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.bid.dto.BidAttachment;
import com.ssafy.bidalarm.global.client.G2bPreSpec;
import com.ssafy.bidalarm.global.config.MyBatisConfig;
import com.ssafy.bidalarm.prespec.domain.CleanedPreSpec;
import com.ssafy.bidalarm.prespec.dto.PreSpecRawValues;
import com.ssafy.bidalarm.prespec.mapper.PreSpecMapper;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-PRESPEC-01.3 케이스 1: 실제 샘플 R26BD00271698을 H2에 저장해 읽은 행에서 값을 읽는다. */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
// _databaseId(h2)를 켜서 upsert가 운영처럼 JSON으로 저장되게 한다 (Red 뒤 지은 승인, 12/05)
@Import(MyBatisConfig.class)
class PreSpecRawReaderMapperTest {

  private static final String NO = "R26BD00271698";
  private static final Path SAMPLE =
      Path.of(
          "..",
          "docs",
          "samples",
          "prespec",
          "getPublicPrcureThngInfoServc__20260907-day-999.json");

  @Autowired PreSpecMapper mapper;
  @Autowired DataSource dataSource;

  @Test
  void 저장했다_읽은_실제_샘플_행에서_첨부_주소와_납품_일수를_샘플_값대로_읽는다() throws IOException {
    JdbcTemplate jdbc = new JdbcTemplate(dataSource);
    jdbc.update("DELETE FROM plan_checklist_item");
    jdbc.update("DELETE FROM watch WHERE pre_spec_no IS NOT NULL");
    jdbc.update("DELETE FROM pre_spec");
    JsonNode item = sampleItem();
    Map<String, String> fields = new LinkedHashMap<>();
    item.fields()
        .forEachRemaining(
            e -> fields.put(e.getKey(), e.getValue().isNull() ? null : e.getValue().asText()));
    mapper.upsert(
        new PreSpecCleaner().clean(new G2bPreSpec(fields, item.toString())),
        LocalDateTime.of(2026, 12, 5, 10, 0, 0));
    CleanedPreSpec row = new PreSpecFinder(mapper).find(NO);

    PreSpecRawValues values = new PreSpecRawReader(new ObjectMapper()).read(row);

    List<String> expectedUrls =
        List.of(item.path("specDocFileUrl1").asText(), item.path("specDocFileUrl2").asText());
    assertThat(values.attachments().stream().map(BidAttachment::url).toList())
        .isEqualTo(expectedUrls);
    assertThat(values.deliveryDays()).isEqualTo(Integer.parseInt(item.path("dlvrDaynum").asText()));
    assertThat(values.deliveryDays()).isEqualTo(750);
    assertThat(item.path("dlvrTmlmtDt").asText()).isEmpty();
    assertThat(values.deliveryDeadline()).isNull();
  }

  private static JsonNode sampleItem() throws IOException {
    JsonNode items =
        new ObjectMapper()
            .readTree(Files.readString(SAMPLE, StandardCharsets.UTF_8))
            .path("response")
            .path("body")
            .path("items");
    for (JsonNode item : items) {
      if (NO.equals(item.path("bfSpecRgstNo").asText())) {
        return item;
      }
    }
    throw new IllegalStateException("샘플에 " + NO + " 없음");
  }
}
