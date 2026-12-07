package com.ssafy.bidalarm.prespec.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.ai.mapper.AiQuestionMapper;
import com.ssafy.bidalarm.global.client.G2bPreSpec;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.prespec.domain.CleanedPreSpec;
import com.ssafy.bidalarm.prespec.dto.PreSpecChecklistResponse;
import com.ssafy.bidalarm.prespec.dto.PreSpecChecklistRow;
import com.ssafy.bidalarm.prespec.mapper.PreSpecChecklistMapper;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

/** FR-PRESPEC-02.3 체크리스트 조회 서비스. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PreSpecChecklistServiceTest {

  private static final Path SAMPLE =
      Path.of(
          "..",
          "docs",
          "samples",
          "prespec",
          "getPublicPrcureThngInfoServc__20260907-day-999.json");

  private static final String NO = "R26BD00271675";
  private static final LocalDateTime MADE_AT = LocalDateTime.of(2026, 12, 7, 10, 0, 0);
  private static final String RESULT_JSON =
      "{\"sections\":[{\"name\":\"제출 서류\",\"items\":[\"사업자등록증 [근거 1]\"]},"
          + "{\"name\":\"투입 인력\",\"items\":[]},"
          + "{\"name\":\"수행 실적\",\"items\":[\"유사 실적 3건\"]}],"
          + "\"citations\":[{\"n\":1,\"title\":\"규격서.pdf\",\"location\":\"3쪽\",\"url\":null}],"
          + "\"notice\":null}";

  @Mock PreSpecFinder finder;
  @Mock PreSpecChecklistMapper mapper;

  PreSpecChecklistService service;

  @BeforeEach
  void setUp() {
    service =
        new PreSpecChecklistService(
            finder, mapper, new ObjectMapper(), mock(AiQuestionMapper.class), Clock.systemUTC());
  }

  private static CleanedPreSpec sampleRow(String preSpecNo) {
    try {
      JsonNode items =
          new ObjectMapper()
              .readTree(Files.readString(SAMPLE, StandardCharsets.UTF_8))
              .path("response")
              .path("body")
              .path("items");
      for (JsonNode item : items) {
        if (preSpecNo.equals(item.path("bfSpecRgstNo").asText())) {
          Map<String, String> fields = new LinkedHashMap<>();
          item.fields()
              .forEachRemaining(
                  e ->
                      fields.put(e.getKey(), e.getValue().isNull() ? null : e.getValue().asText()));
          return new PreSpecCleaner().clean(new G2bPreSpec(fields, item.toString()));
        }
      }
      throw new IllegalStateException("샘플에 없는 번호: " + preSpecNo);
    } catch (IOException e) {
      throw new IllegalStateException(e);
    }
  }

  // 케이스 3
  @Test
  void 저장본이_있으면_DB의_번호와_세_칸_근거_안내_만든_시각을_record로_돌려준다() {
    given(finder.find(" r26bd00271675 ")).willReturn(sampleRow(NO));
    given(mapper.findByNo(NO))
        .willReturn(Optional.of(new PreSpecChecklistRow(NO, RESULT_JSON, MADE_AT)));

    PreSpecChecklistResponse result = service.get(" r26bd00271675 ");

    assertThat(result.preSpecNo()).isEqualTo(NO);
    PreSpecChecklistResponse.Checklist checklist = result.checklist();
    assertThat(checklist.sections())
        .extracting(PreSpecChecklistResponse.Section::name)
        .containsExactly("제출 서류", "투입 인력", "수행 실적");
    assertThat(checklist.sections().get(0).items()).containsExactly("사업자등록증 [근거 1]");
    assertThat(checklist.sections().get(1).items()).isEmpty();
    assertThat(checklist.sections().get(2).items()).containsExactly("유사 실적 3건");
    assertThat(checklist.citations())
        .containsExactly(new PreSpecChecklistResponse.Citation(1, "규격서.pdf", "3쪽", null));
    assertThat(checklist.notice()).isNull();
    assertThat(checklist.madeAt()).isEqualTo(MADE_AT);
  }

  // 케이스 4
  @Test
  void 저장본이_없으면_checklist가_null이다() {
    given(finder.find(NO)).willReturn(sampleRow(NO));
    given(mapper.findByNo(NO)).willReturn(Optional.empty());

    PreSpecChecklistResponse result = service.get(NO);

    assertThat(result.preSpecNo()).isEqualTo(NO);
    assertThat(result.checklist()).isNull();
  }

  // 케이스 5
  @Test
  void 사전규격이_없으면_PRE_SPEC_NOT_FOUND가_그대로_올라가고_저장본은_찾지_않는다() {
    given(finder.find(NO)).willThrow(new BusinessException(ErrorCode.PRE_SPEC_NOT_FOUND));

    BusinessException e = catchThrowableOfType(BusinessException.class, () -> service.get(NO));

    assertThat(e).isNotNull();
    assertThat(e.getErrorCode()).isEqualTo(ErrorCode.PRE_SPEC_NOT_FOUND);
    verifyNoInteractions(mapper);
  }
}
