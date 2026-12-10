package com.ssafy.bidalarm.prespec.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.bid.dto.BidAttachment;
import com.ssafy.bidalarm.prespec.domain.CleanedPreSpec;
import com.ssafy.bidalarm.prespec.dto.PreSpecRawValues;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

/** FR-PRESPEC-01.3 raw_json에서 첨부·사업 기간 읽기 (만든 JSON). 케이스 1은 PreSpecRawReaderMapperTest. */
@ExtendWith(OutputCaptureExtension.class)
class PreSpecRawReaderTest {

  private static final String NO = "R26BD00999999";

  private final PreSpecRawReader reader = new PreSpecRawReader(new ObjectMapper());

  private static CleanedPreSpec row(String rawJson) {
    return new CleanedPreSpec(NO, "사업명", null, null, null, null, null, null, null, null, rawJson);
  }

  private static List<String> urls(PreSpecRawValues values) {
    return values.attachments().stream().map(BidAttachment::url).toList();
  }

  // 2
  @Test
  void 첨부_주소_1부터_5번은_번호_순서로_나오고_6번은_읽지_않으며_파일이름은_null이다() {
    String json =
        "{\"specDocFileUrl5\":\"https://e\",\"specDocFileUrl3\":\"https://c\","
            + "\"specDocFileUrl1\":\"https://a\",\"specDocFileUrl2\":\"https://b\","
            + "\"specDocFileUrl4\":\"https://d\",\"specDocFileUrl6\":\"https://f\"}";

    PreSpecRawValues values = reader.read(row(json));

    assertThat(urls(values))
        .containsExactly("https://a", "https://b", "https://c", "https://d", "https://e");
    assertThat(values.attachments()).allSatisfy(a -> assertThat(a.fileName()).isNull());
  }

  // 3
  @Test
  void 빈_값_공백뿐_숫자_객체인_칸은_건너뛰고_앞뒤_공백은_지운다() {
    String json =
        "{\"specDocFileUrl1\":\"\",\"specDocFileUrl2\":\"  https://a  \","
            + "\"specDocFileUrl3\":\"   \",\"specDocFileUrl4\":123,"
            + "\"specDocFileUrl5\":{\"x\":\"https://z\"}}";

    PreSpecRawValues values = reader.read(row(json));

    assertThat(urls(values)).containsExactly("https://a");
  }

  // 4
  @Test
  void 주소_칸이_모두_비면_첨부는_빈_목록이다() {
    String json =
        "{\"specDocFileUrl1\":\"\",\"specDocFileUrl2\":\"\",\"specDocFileUrl3\":\"\","
            + "\"specDocFileUrl4\":\"\",\"specDocFileUrl5\":\"\"}";

    assertThat(reader.read(row(json)).attachments()).isEmpty();
  }

  // 5
  @ParameterizedTest
  @CsvSource({"570,570", "' 570 ',570", "1,1", "2147483647,2147483647"})
  void 납품_일수가_0보다_큰_정수_글자면_정수로_읽는다(String text, int expected) {
    String json = "{\"dlvrDaynum\":\"" + text + "\"}";

    assertThat(reader.read(row(json)).deliveryDays()).isEqualTo(expected);
  }

  // 6
  @ParameterizedTest
  @ValueSource(
      strings = {
        "\"\"",
        "\"0\"",
        "\"-3\"",
        "\"12.5\"",
        "\"1,000\"",
        "\"+570\"",
        "\"2147483648\"",
        "570"
      })
  void 납품_일수가_정수_글자가_아니거나_범위_밖이면_null이다(String jsonValue) {
    String json = "{\"dlvrDaynum\":" + jsonValue + "}";

    assertThat(reader.read(row(json)).deliveryDays()).isNull();
  }

  // 7
  @Test
  void 납품_기한이_연월일_시분초_모양이면_그_시각으로_읽는다() {
    String json = "{\"dlvrTmlmtDt\":\"2026-12-18 00:00:00\"}";

    assertThat(reader.read(row(json)).deliveryDeadline())
        .isEqualTo(LocalDateTime.of(2026, 12, 18, 0, 0));
  }

  // 8
  @ParameterizedTest
  @ValueSource(strings = {"", "2026-12-18", "2026-02-30 00:00:00", "2026-12-18T00:00:00"})
  void 납품_기한이_비었거나_모양이_다르거나_없는_날짜면_null이고_로그를_남기지_않는다(String text, CapturedOutput output) {
    String json = "{\"dlvrTmlmtDt\":\"" + text + "\"}";

    assertThat(reader.read(row(json)).deliveryDeadline()).isNull();
    assertThat(output.getAll()).doesNotContain(NO).doesNotContain("WARN");
  }

  // 9
  @Test
  void 납품_일수와_납품_기한이_둘_다_있으면_둘_다_담는다() {
    String json = "{\"dlvrDaynum\":\"30\",\"dlvrTmlmtDt\":\"2026-12-18 00:00:00\"}";

    PreSpecRawValues values = reader.read(row(json));

    assertThat(values.deliveryDays()).isEqualTo(30);
    assertThat(values.deliveryDeadline()).isEqualTo(LocalDateTime.of(2026, 12, 18, 0, 0));
  }

  // 10
  @ParameterizedTest
  @ValueSource(strings = {"{깨진 json", "[]", "\"문자열\"", "null"})
  @NullSource
  void raw_json이_깨졌거나_객체가_아니거나_NULL이면_빈_값과_사전규격번호가_든_WARN_로그(
      String rawJson, CapturedOutput output) {
    PreSpecRawValues values = reader.read(row(rawJson));

    assertThat(values.attachments()).isEmpty();
    assertThat(values.deliveryDays()).isNull();
    assertThat(values.deliveryDeadline()).isNull();
    assertThat(output.getAll()).contains("WARN").contains(NO);
  }
}
