package com.ssafy.bidalarm.prespec.dto;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.bid.dto.BidAttachment;
import com.ssafy.bidalarm.global.client.G2bPreSpec;
import com.ssafy.bidalarm.prespec.domain.CleanedPreSpec;
import com.ssafy.bidalarm.prespec.service.PreSpecCleaner;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PreSpecDetailTest {

  private static final Path SAMPLE =
      Path.of(
          "..",
          "docs",
          "samples",
          "prespec",
          "getPublicPrcureThngInfoServc__20260907-day-999.json");

  private static final PreSpecRawValues EMPTY_RAW = new PreSpecRawValues(List.of(), null, null);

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

  private static CleanedPreSpec row(Long budget, String bidNoticeNos) {
    return new CleanedPreSpec(
        "R26BD00000001", "사업명", null, null, budget, null, null, null, bidNoticeNos, null, null);
  }

  private static PreSpecDetail detailOf(CleanedPreSpec row) {
    return PreSpecDetail.from(row, EMPTY_RAW, null, false, null, null);
  }

  @Test
  void 샘플_정제_행으로_기본_칼럼이_채워진다() {
    PreSpecDetail d = detailOf(sampleRow("R26BD00271675"));

    assertThat(d.preSpecNo()).isEqualTo("R26BD00271675");
    assertThat(d.title()).isEqualTo("스케일업그라운드 건립 설계 용역");
    assertThat(d.orderAgencyName()).isEqualTo("포항공과대학교");
    assertThat(d.demandAgencyName()).isEqualTo("포항공과대학교");
    assertThat(d.budgetAmount()).isEqualTo(3170000000L);
    assertThat(d.opinionCloseAt()).isEqualTo(LocalDateTime.of(2026, 9, 12, 23, 59));
    assertThat(d.registeredAt()).isEqualTo(LocalDateTime.of(2026, 9, 7, 7, 5, 58));
  }

  @Test
  void 번호와_사업명만_있으면_나머지는_null이고_공고번호는_빈_리스트다() {
    CleanedPreSpec onlyRequired =
        new CleanedPreSpec(
            "R26BD00000001", "사업명", null, null, null, null, null, null, null, null, null);

    PreSpecDetail d = detailOf(onlyRequired);

    assertThat(d.orderAgencyName()).isNull();
    assertThat(d.demandAgencyName()).isNull();
    assertThat(d.budgetAmount()).isNull();
    assertThat(d.opinionCloseAt()).isNull();
    assertThat(d.registeredAt()).isNull();
    assertThat(d.bidNoticeNos()).isEmpty();
  }

  @Test
  void 배정예산_0은_0_그대로다() {
    assertThat(detailOf(row(0L, null)).budgetAmount()).isEqualTo(0L);
  }

  @Test
  void 배정예산_1은_1_그대로다() {
    assertThat(detailOf(row(1L, null)).budgetAmount()).isEqualTo(1L);
  }

  @Test
  void 연결_공고번호_6개가_순서_그대로_나온다() {
    PreSpecDetail d = detailOf(sampleRow("R26BD00271676"));

    assertThat(d.bidNoticeNos())
        .containsExactly(
            "R26BK01786859",
            "R26BK01730527",
            "R26BK01745985",
            "R26BK01766196",
            "R26BK01764999",
            "R26BK01786676");
  }

  @Test
  void 공백_빈_토큰_중복은_정리해서_나온다() {
    PreSpecDetail d = detailOf(row(null, "R26BK01, R26BK02,, ,R26BK01"));

    assertThat(d.bidNoticeNos()).containsExactly("R26BK01", "R26BK02");
  }

  @Test
  void 빈_문자열_공백만_null이면_공고번호는_빈_리스트다() {
    assertThat(detailOf(row(null, "")).bidNoticeNos()).isEmpty();
    assertThat(detailOf(row(null, "   ")).bidNoticeNos()).isEmpty();
    assertThat(detailOf(row(null, null)).bidNoticeNos()).isEmpty();
  }

  @Test
  void 공고번호의_대소문자는_바꾸지_않는다() {
    PreSpecDetail d = detailOf(row(null, "r26bk01727714"));

    assertThat(d.bidNoticeNos()).containsExactly("r26bk01727714");
  }

  @Test
  void raw_값과_수집시각_관심_메모는_받은_그대로_담긴다() {
    List<BidAttachment> attachments =
        List.of(new BidAttachment(null, "https://a"), new BidAttachment(null, "https://b"));
    LocalDateTime deadline = LocalDateTime.of(2026, 12, 18, 0, 0);
    LocalDateTime collectedAt = LocalDateTime.of(2026, 12, 5, 10, 0);
    PreSpecRawValues raw = new PreSpecRawValues(attachments, 570, deadline);

    PreSpecDetail d =
        PreSpecDetail.from(sampleRow("R26BD00271675"), raw, collectedAt, true, "메모", null);

    assertThat(d.attachments()).isEqualTo(attachments);
    assertThat(d.deliveryDays()).isEqualTo(570);
    assertThat(d.deliveryDeadline()).isEqualTo(deadline);
    assertThat(d.collectedAt()).isEqualTo(collectedAt);
    assertThat(d.watched()).isTrue();
    assertThat(d.memo()).isEqualTo("메모");
  }
}
