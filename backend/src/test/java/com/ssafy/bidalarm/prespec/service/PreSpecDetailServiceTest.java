package com.ssafy.bidalarm.prespec.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.agency.mapper.AgencyMapper;
import com.ssafy.bidalarm.bid.dto.BidAttachment;
import com.ssafy.bidalarm.bid.mapper.CollectLogMapper;
import com.ssafy.bidalarm.global.client.G2bPreSpec;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.prespec.domain.CleanedPreSpec;
import com.ssafy.bidalarm.prespec.dto.PreSpecDetail;
import com.ssafy.bidalarm.prespec.dto.PreSpecRawValues;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

/** FR-PRESPEC-01.4 상세 응답 조립. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PreSpecDetailServiceTest {

  private static final Path SAMPLE =
      Path.of(
          "..",
          "docs",
          "samples",
          "prespec",
          "getPublicPrcureThngInfoServc__20260907-day-999.json");

  private static final String NO = "R26BD00271675";
  private static final LocalDateTime DEADLINE = LocalDateTime.of(2026, 12, 18, 0, 0);
  private static final LocalDateTime COLLECTED = LocalDateTime.of(2026, 12, 5, 10, 0);

  @Mock PreSpecFinder finder;
  @Mock PreSpecRawReader rawReader;
  @Mock CollectLogMapper collectLogMapper;
  @Mock AgencyMapper agencyMapper;

  @InjectMocks PreSpecDetailService service;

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

  private static List<BidAttachment> attachments() {
    return List.of(
        new BidAttachment(null, "https://example.com/spec/1"),
        new BidAttachment(null, "https://example.com/spec/2"));
  }

  private void givenNormal(Optional<LocalDateTime> collectedAt) {
    CleanedPreSpec row = sampleRow(NO);
    given(finder.find(NO)).willReturn(row);
    given(rawReader.read(row)).willReturn(new PreSpecRawValues(attachments(), 570, DEADLINE));
    given(collectLogMapper.findLastPreSpecSuccessEnd()).willReturn(collectedAt);
  }

  @Test
  void 정상이면_칼럼_raw값_수집시각이_채워진_상세가_조립된다() {
    givenNormal(Optional.of(COLLECTED));

    PreSpecDetail res = service.getDetail(NO);

    assertThat(res.preSpecNo()).isEqualTo(NO);
    assertThat(res.title()).isEqualTo("스케일업그라운드 건립 설계 용역");
    assertThat(res.budgetAmount()).isEqualTo(3170000000L);
    assertThat(res.attachments()).containsExactlyElementsOf(attachments());
    assertThat(res.deliveryDays()).isEqualTo(570);
    assertThat(res.deliveryDeadline()).isEqualTo(DEADLINE);
    assertThat(res.collectedAt()).isEqualTo(COLLECTED);
    assertThat(res.watched()).isFalse();
    assertThat(res.memo()).isNull();
  }

  @Test
  void 수집_성공_기록이_없으면_collectedAt만_null이다() {
    givenNormal(Optional.empty());

    PreSpecDetail res = service.getDetail(NO);

    assertThat(res.collectedAt()).isNull();
    assertThat(res.preSpecNo()).isEqualTo(NO);
    assertThat(res.attachments()).containsExactlyElementsOf(attachments());
    assertThat(res.deliveryDays()).isEqualTo(570);
    assertThat(res.deliveryDeadline()).isEqualTo(DEADLINE);
    assertThat(res.watched()).isFalse();
    assertThat(res.memo()).isNull();
  }

  @Test
  void 사전규격이_없으면_PRE_SPEC_NOT_FOUND가_그대로_올라가고_다른_의존은_부르지_않는다() {
    given(finder.find("R26BD00000000"))
        .willThrow(new BusinessException(ErrorCode.PRE_SPEC_NOT_FOUND));

    assertThatThrownBy(() -> service.getDetail("R26BD00000000"))
        .isInstanceOfSatisfying(
            BusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.PRE_SPEC_NOT_FOUND));

    verifyNoInteractions(rawReader, collectLogMapper);
  }

  @Test
  void 입력이_잘못되면_INVALID_INPUT이_그대로_올라가고_다른_의존은_부르지_않는다() {
    given(finder.find(" ")).willThrow(new BusinessException(ErrorCode.INVALID_INPUT));

    assertThatThrownBy(() -> service.getDetail(" "))
        .isInstanceOfSatisfying(
            BusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.INVALID_INPUT));

    verifyNoInteractions(rawReader, collectLogMapper);
  }

  @Test
  void 앞뒤_공백과_소문자_입력은_정리하지_않고_finder에_그대로_넘긴다() {
    given(finder.find(" r26bd00271675 ")).willReturn(sampleRow(NO));
    given(rawReader.read(sampleRow(NO))).willReturn(new PreSpecRawValues(List.of(), null, null));
    given(collectLogMapper.findLastPreSpecSuccessEnd()).willReturn(Optional.empty());

    service.getDetail(" r26bd00271675 ");

    verify(finder).find(" r26bd00271675 ");
  }

  private CleanedPreSpec withDemand(String demandAgencyName) {
    CleanedPreSpec r = sampleRow(NO);
    return new CleanedPreSpec(
        r.preSpecNo(),
        r.title(),
        r.orderAgencyName(),
        demandAgencyName,
        r.budgetAmount(),
        r.opinionCloseAt(),
        r.registeredAt(),
        r.changedAt(),
        r.bidNoticeNos(),
        r.specDocUrl(),
        r.rawJson());
  }

  // 6
  @Test
  void 실수요기관_이름의_앞뒤_공백을_떼고_조회해_agencyCode가_채워진다() {
    CleanedPreSpec row = withDemand(" 강남구 ");
    given(finder.find(NO)).willReturn(row);
    given(rawReader.read(row)).willReturn(new PreSpecRawValues(List.of(), null, null));
    given(collectLogMapper.findLastPreSpecSuccessEnd()).willReturn(Optional.empty());
    given(agencyMapper.findSoleCodeByName("강남구")).willReturn(Optional.of("A1"));

    PreSpecDetail res = service.getDetail(NO);

    assertThat(res.agencyCode()).isEqualTo("A1");
    verify(agencyMapper).findSoleCodeByName("강남구");
    verify(agencyMapper, never()).findSoleCodeByName(row.orderAgencyName());
  }

  // 7
  @ParameterizedTest
  @NullSource
  @ValueSource(strings = {"   "})
  void 실수요기관이_null이거나_공백뿐이면_agencyCode는_null이고_조회하지_않는다(String demand) {
    CleanedPreSpec row = withDemand(demand);
    given(finder.find(NO)).willReturn(row);
    given(rawReader.read(row)).willReturn(new PreSpecRawValues(List.of(), null, null));
    given(collectLogMapper.findLastPreSpecSuccessEnd()).willReturn(Optional.empty());

    PreSpecDetail res = service.getDetail(NO);

    assertThat(res.agencyCode()).isNull();
    verify(agencyMapper, never()).findSoleCodeByName(anyString());
  }
}
