package com.ssafy.bidalarm.prespec.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.client.G2bPreSpec;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.prespec.domain.CleanedPreSpec;
import com.ssafy.bidalarm.prespec.service.PreSpecCleaner;
import com.ssafy.bidalarm.prespec.service.PreSpecFinder;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-PRESPEC-01.1 상세 조회·번호 정리·404 (실제 샘플 R26BD00271675). */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class PreSpecFinderMapperTest {

  private static final String NO = "R26BD00271675";
  private static final Path SAMPLE =
      Path.of(
          "..",
          "docs",
          "samples",
          "prespec",
          "getPublicPrcureThngInfoServc__20260907-day-999.json");

  @Autowired PreSpecMapper mapper;
  @Autowired DataSource dataSource;

  PreSpecFinder finder;

  @BeforeEach
  void setUp() throws IOException {
    JdbcTemplate jdbc = new JdbcTemplate(dataSource);
    jdbc.update("DELETE FROM plan_checklist_item");
    jdbc.update("DELETE FROM watch WHERE pre_spec_no IS NOT NULL");
    jdbc.update("DELETE FROM pre_spec");
    mapper.upsert(sampleCleaned(), LocalDateTime.of(2026, 12, 5, 10, 0, 0));
    finder = new PreSpecFinder(mapper);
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

  @Test
  void 저장된_사전규격을_원문까지_읽고_본공고_연결과_의견_마감이_지나도_돌려준다() {
    CleanedPreSpec result = finder.find(NO);

    assertThat(result.title()).isEqualTo("스케일업그라운드 건립 설계 용역");
    assertThat(result.bidNoticeNos()).isEqualTo("R26BK01727714");
    assertThat(result.rawJson()).isNotNull().contains(NO);
  }

  @Test
  void 사전규격이_없으면_PRE_SPEC_NOT_FOUND다() {
    BusinessException e =
        catchThrowableOfType(BusinessException.class, () -> finder.find("R26BD00000000"));

    assertThat(e).isNotNull();
    assertThat(e.getErrorCode()).isEqualTo(ErrorCode.PRE_SPEC_NOT_FOUND);
  }

  @Test
  void 소문자로_입력해도_대문자로_바꿔_DB의_사전규격을_찾는다() {
    CleanedPreSpec result = finder.find("r26bd00271675");

    assertThat(result.preSpecNo()).isEqualTo(NO);
  }

  @Test
  void 번호_중간에_공백이_있으면_PRE_SPEC_NOT_FOUND다() {
    BusinessException e =
        catchThrowableOfType(BusinessException.class, () -> finder.find("R26BD 00271675"));

    assertThat(e).isNotNull();
    assertThat(e.getErrorCode()).isEqualTo(ErrorCode.PRE_SPEC_NOT_FOUND);
  }
}
