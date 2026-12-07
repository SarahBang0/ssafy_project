package com.ssafy.bidalarm.prespec.controller;

import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.client.G2bPreSpec;
import com.ssafy.bidalarm.prespec.domain.CleanedPreSpec;
import com.ssafy.bidalarm.prespec.mapper.PreSpecMapper;
import com.ssafy.bidalarm.prespec.service.PreSpecCleaner;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** FR-PRESPEC-02.3 GET /api/pre-specs/{preSpecNo}/checklist (비로그인, 실제 H2 데이터). */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PreSpecChecklistControllerTest {

  private static final String NO = "R26BD00271675";
  private static final Path SAMPLE =
      Path.of(
          "..",
          "docs",
          "samples",
          "prespec",
          "getPublicPrcureThngInfoServc__20260907-day-999.json");
  private static final String RESULT_JSON =
      "{\"sections\":[{\"name\":\"제출 서류\",\"items\":[\"사업자등록증 [근거 1]\"]},"
          + "{\"name\":\"투입 인력\",\"items\":[]},"
          + "{\"name\":\"수행 실적\",\"items\":[\"유사 실적 3건\"]}],"
          + "\"citations\":[{\"n\":1,\"title\":\"규격서.pdf\",\"location\":\"3쪽\",\"url\":null}],"
          + "\"notice\":null}";

  @Autowired MockMvc mockMvc;
  @Autowired PreSpecMapper preSpecMapper;
  @Autowired DataSource dataSource;

  JdbcTemplate jdbc;

  @BeforeEach
  void setUp() throws IOException {
    jdbc = new JdbcTemplate(dataSource);
    jdbc.update("DELETE FROM pre_spec_checklist");
    preSpecMapper.upsert(sampleCleaned(), LocalDateTime.of(2026, 12, 5, 10, 0, 0));
  }

  private CleanedPreSpec sampleCleaned() throws IOException {
    JsonNode items =
        new ObjectMapper()
            .readTree(Files.readString(SAMPLE, StandardCharsets.UTF_8))
            .path("response")
            .path("body")
            .path("items");
    for (JsonNode item : items) {
      if (NO.equals(item.path("bfSpecRgstNo").asText())) {
        Map<String, String> fields = new LinkedHashMap<>();
        item.fields()
            .forEachRemaining(
                e -> fields.put(e.getKey(), e.getValue().isNull() ? null : e.getValue().asText()));
        return new PreSpecCleaner().clean(new G2bPreSpec(fields, item.toString()));
      }
    }
    throw new IllegalStateException("샘플에 " + NO + " 없음");
  }

  private void 저장본을_넣는다() {
    jdbc.update(
        "INSERT INTO pre_spec_checklist (pre_spec_no, result_json, made_at) VALUES (?, ? FORMAT JSON, ?)",
        NO,
        RESULT_JSON,
        LocalDateTime.of(2026, 12, 7, 10, 0, 0));
  }

  // 케이스 6
  @Test
  void 비로그인으로_저장본을_부르면_200과_KST_시각_null_안내_null_근거_주소를_준다() throws Exception {
    저장본을_넣는다();

    mockMvc
        .perform(get("/api/pre-specs/" + NO + "/checklist"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.preSpecNo").value(NO))
        .andExpect(jsonPath("$.data.checklist.sections[0].name").value("제출 서류"))
        .andExpect(jsonPath("$.data.checklist.madeAt").value("2026-12-07T10:00:00+09:00"))
        .andExpect(jsonPath("$.data.checklist.notice").value(nullValue()))
        .andExpect(jsonPath("$.data.checklist.citations[0].url").value(nullValue()));
  }

  // 케이스 7
  @Test
  void 번호가_공백뿐이면_400_INVALID_INPUT이다() throws Exception {
    mockMvc
        .perform(get(URI.create("/api/pre-specs/%20%20%20/checklist")))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }

  // 케이스 7
  @Test
  void 없는_번호면_404_PRE_SPEC_NOT_FOUND이다() throws Exception {
    mockMvc
        .perform(get("/api/pre-specs/R26BD00000000/checklist"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error.code").value("PRE_SPEC_NOT_FOUND"));
  }

  // 케이스 8 (회귀 보호)
  @Test
  void 맞춤_목록은_비로그인이면_계속_401이다() throws Exception {
    mockMvc
        .perform(get("/api/pre-specs/recommended"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
  }

  // 케이스 8 (회귀 보호)
  @Test
  void 상세는_비로그인이어도_계속_200이다() throws Exception {
    mockMvc.perform(get("/api/pre-specs/" + NO)).andExpect(status().isOk());
  }
}
