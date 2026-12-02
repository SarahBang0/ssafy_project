package com.ssafy.bidalarm.prespec.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.client.G2bPreSpec;
import com.ssafy.bidalarm.prespec.domain.CleanedPreSpec;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TimeZone;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class PreSpecCleanerTest {

  private static final Path SAMPLE_DIR = Path.of("..", "docs", "samples", "prespec");
  private static final Path DAY_10 =
      SAMPLE_DIR.resolve("getPublicPrcureThngInfoServc__20260907-day.json");
  private static final Path DAY_241 =
      SAMPLE_DIR.resolve("getPublicPrcureThngInfoServc__20260907-day-999.json");
  private static final ObjectMapper MAPPER = new ObjectMapper();

  private final PreSpecCleaner cleaner = new PreSpecCleaner();
  private final TimeZone originalZone = TimeZone.getDefault();

  @AfterEach
  void 시간대를_되돌린다() {
    TimeZone.setDefault(originalZone);
  }

  // ---- 도우미 ----

  /** 샘플 파일의 items를 G2bPreSpecClient가 하는 방식(필드 문자열 Map + item 원문 JSON)으로 만든다. */
  private static List<G2bPreSpec> load(Path file) throws IOException {
    JsonNode items =
        MAPPER.readTree(Files.readString(file, StandardCharsets.UTF_8)).at("/response/body/items");
    List<G2bPreSpec> list = new ArrayList<>();
    for (JsonNode item : items) {
      Map<String, String> fields = new LinkedHashMap<>();
      item.fields()
          .forEachRemaining(
              e -> fields.put(e.getKey(), e.getValue().isNull() ? null : e.getValue().asText()));
      list.add(new G2bPreSpec(fields, item.toString()));
    }
    return list;
  }

  private static G2bPreSpec find(Path file, String no) throws IOException {
    return load(file).stream().filter(p -> no.equals(p.bfSpecRgstNo())).findFirst().orElseThrow();
  }

  private static Map<String, String> required() {
    Map<String, String> fields = new LinkedHashMap<>();
    fields.put("bfSpecRgstNo", "R26BD00000001");
    fields.put("prdctClsfcNoNm", "테스트 사업");
    return fields;
  }

  private static G2bPreSpec synthetic(Map<String, String> fields) {
    return new G2bPreSpec(fields, "{}");
  }

  private static LocalDateTime dt(String iso) {
    return LocalDateTime.parse(iso);
  }

  // ---- 1 ----
  @Test
  void 샘플_정상_사전규격은_칼럼_전체가_기대값과_같다() throws IOException {
    // Given
    G2bPreSpec p = find(DAY_10, "R26BD00271675");
    CleanedPreSpec expected =
        new CleanedPreSpec(
            "R26BD00271675",
            "스케일업그라운드 건립 설계 용역",
            "포항공과대학교",
            "포항공과대학교",
            3170000000L,
            dt("2026-09-12T23:59:00"),
            dt("2026-09-07T07:05:58"),
            dt("2026-09-07T07:06:00"),
            "R26BK01727714",
            p.fields().get("specDocFileUrl1"),
            p.rawJson());

    // When
    CleanedPreSpec actual = cleaner.clean(p);

    // Then
    assertThat(actual).isEqualTo(expected);
  }

  // ---- 2 ----
  @Test
  void 변경일시가_빈_값이면_NULL이고_본공고_여러_건은_쉼표_문자열_그대로다() throws IOException {
    // Given
    G2bPreSpec p = find(DAY_10, "R26BD00271676");

    // When
    CleanedPreSpec actual = cleaner.clean(p);

    // Then
    assertThat(actual.changedAt()).isNull();
    assertThat(actual.bidNoticeNos())
        .isEqualTo(
            "R26BK01786859,R26BK01730527,R26BK01745985,R26BK01766196,R26BK01764999,R26BK01786676");
  }

  @Test
  void 본공고번호_앞뒤_공백은_제거되고_빈_값은_NULL이다() {
    // Given
    Map<String, String> padded = required();
    padded.put("bidNtceNoList", " R26BK01727714 ");
    Map<String, String> empty = required();
    empty.put("bidNtceNoList", "");

    // When
    CleanedPreSpec a = cleaner.clean(synthetic(padded));
    CleanedPreSpec b = cleaner.clean(synthetic(empty));

    // Then
    assertThat(a.bidNoticeNos()).isEqualTo("R26BK01727714");
    assertThat(b.bidNoticeNos()).isNull();
  }

  // ---- 3 ----
  @Test
  void 첨부_URL이_빈_값이면_NULL이고_나머지는_정상이다() throws IOException {
    // Given
    G2bPreSpec p = find(DAY_241, "R26BD00271700");

    // When
    CleanedPreSpec actual = cleaner.clean(p);

    // Then
    assertThat(actual.specDocUrl()).isNull();
    assertThat(actual.preSpecNo()).isEqualTo("R26BD00271700");
    assertThat(actual.title()).isEqualTo(p.fields().get("prdctClsfcNoNm").strip());
    assertThat(actual.budgetAmount()).isEqualTo(2638000000L);
  }

  // ---- 4 ----
  @Test
  void 사업명_끝_공백은_제거된다() throws IOException {
    // Given
    G2bPreSpec p = find(DAY_241, "R26BD00271764");

    // When
    CleanedPreSpec actual = cleaner.clean(p);

    // Then
    assertThat(actual.title()).isEqualTo("2026년 쇄빙연구선 아라온호 선박보험 가입");
  }

  // ---- 5 ----
  @Test
  void 금액_0은_샘플에서_그대로_0이다() throws IOException {
    // Given
    G2bPreSpec p = find(DAY_241, "R26BD00271767");

    // When
    CleanedPreSpec actual = cleaner.clean(p);

    // Then
    assertThat(actual.budgetAmount()).isEqualTo(0L);
  }

  @Test
  void 금액_1은_그대로_1이다() {
    // Given
    Map<String, String> f = required();
    f.put("asignBdgtAmt", "1");

    // When
    CleanedPreSpec actual = cleaner.clean(synthetic(f));

    // Then
    assertThat(actual.budgetAmount()).isEqualTo(1L);
  }

  @Test
  void 금액이_비었거나_없거나_숫자_형식이_아니면_NULL이다() {
    // Given
    String[] bad = {"", "abc", "1000.5", "-5", "1,000"};

    // When / Then
    for (String value : bad) {
      Map<String, String> f = required();
      f.put("asignBdgtAmt", value);
      assertThat(cleaner.clean(synthetic(f)).budgetAmount()).as("금액 [%s]", value).isNull();
    }
    assertThat(cleaner.clean(synthetic(required())).budgetAmount()).as("금액 없음").isNull();
  }

  // ---- 6 ----
  @Test
  void 의견마감이_분까지만_있으면_초는_0으로_읽는다() {
    // Given
    Map<String, String> f = required();
    f.put("opninRgstClseDt", "2026-09-12 23:59");

    // When
    CleanedPreSpec actual = cleaner.clean(synthetic(f));

    // Then
    assertThat(actual.opinionCloseAt()).isEqualTo(dt("2026-09-12T23:59:00"));
  }

  @Test
  void 의견마감이_날짜_형식이_아니면_그_칸만_NULL이고_다른_칸은_정상이다() {
    // Given
    Map<String, String> compact = required();
    compact.put("opninRgstClseDt", "20260912");
    compact.put("rgstDt", "2026-09-07 07:05:58");
    Map<String, String> garbage = required();
    garbage.put("opninRgstClseDt", "abc");
    garbage.put("rgstDt", "2026-09-07 07:05:58");

    // When
    CleanedPreSpec a = cleaner.clean(synthetic(compact));
    CleanedPreSpec b = cleaner.clean(synthetic(garbage));

    // Then
    assertThat(a.opinionCloseAt()).isNull();
    assertThat(a.registeredAt()).isEqualTo(dt("2026-09-07T07:05:58"));
    assertThat(a.title()).isEqualTo("테스트 사업");
    assertThat(b.opinionCloseAt()).isNull();
    assertThat(b.registeredAt()).isEqualTo(dt("2026-09-07T07:05:58"));
  }

  // ---- 7 ----
  @Test
  void 시스템_시간대가_UTC여도_1번과_같은_날짜가_나온다() throws IOException {
    // Given
    TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
    G2bPreSpec p = find(DAY_10, "R26BD00271675");

    // When
    CleanedPreSpec actual = cleaner.clean(p);

    // Then
    assertThat(actual.opinionCloseAt()).isEqualTo(dt("2026-09-12T23:59:00"));
    assertThat(actual.registeredAt()).isEqualTo(dt("2026-09-07T07:05:58"));
    assertThat(actual.changedAt()).isEqualTo(dt("2026-09-07T07:06:00"));
  }

  // ---- 8 ----
  @Test
  void 번호가_공백뿐이면_필수값_없음이고_예외는_없다() {
    // Given
    Map<String, String> f = required();
    f.put("bfSpecRgstNo", "  ");

    // When
    CleanedPreSpec actual = cleaner.clean(synthetic(f));

    // Then
    assertThat(actual.hasRequired()).isFalse();
  }

  @Test
  void 사업명이_빈_값이면_필수값_없음이고_예외는_없다() {
    // Given
    Map<String, String> f = required();
    f.put("prdctClsfcNoNm", "");

    // When
    CleanedPreSpec actual = cleaner.clean(synthetic(f));

    // Then
    assertThat(actual.hasRequired()).isFalse();
  }

  @Test
  void 번호와_사업명만_있어도_필수값_있음이다() {
    // Given
    G2bPreSpec p = synthetic(required());

    // When
    CleanedPreSpec actual = cleaner.clean(p);

    // Then
    assertThat(actual.hasRequired()).isTrue();
  }

  // ---- 9 ----
  @Test
  void 사업명_301자는_자르지_않는다() {
    // Given
    String title = "가".repeat(301);
    assertThat(title).hasSize(301);
    Map<String, String> f = required();
    f.put("prdctClsfcNoNm", title);

    // When
    CleanedPreSpec actual = cleaner.clean(synthetic(f));

    // Then
    assertThat(actual.title()).hasSize(301).isEqualTo(title);
  }

  // ---- 10 ----
  @Test
  void 샘플_241건_전부_예외_없이_정제되고_필수값이_있다() throws IOException {
    // Given
    List<G2bPreSpec> all = load(DAY_241);
    assertThat(all).hasSize(241);

    // When / Then
    for (G2bPreSpec p : all) {
      CleanedPreSpec[] holder = new CleanedPreSpec[1];
      assertThatCode(() -> holder[0] = cleaner.clean(p)).doesNotThrowAnyException();
      assertThat(holder[0].hasRequired()).as(p.bfSpecRgstNo()).isTrue();
    }
  }
}
