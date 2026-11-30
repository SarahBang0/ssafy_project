package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.bid.domain.CleanedBidNotice;
import com.ssafy.bidalarm.global.client.G2bBidNotice;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class BidNoticeCleanerTest {

  private static final Path SAMPLE_DIR = Path.of("..", "docs", "samples", "bid");
  private static final Path ONE_BID =
      SAMPLE_DIR.resolve("getBidPblancListInfoServc__R26BK01736987.json");
  private static final Path DAY_100 =
      SAMPLE_DIR.resolve("getBidPblancListInfoServc__20261016-day-100.json");
  private static final ObjectMapper MAPPER = new ObjectMapper();

  private final BidNoticeCleaner cleaner = new BidNoticeCleaner();

  // ---- 도우미 ----

  /** 샘플 파일의 items를 G2bBidClient가 하는 방식(필드 문자열 Map + item 원문 JSON)으로 만든다. */
  private static List<G2bBidNotice> load(Path file) throws IOException {
    JsonNode items =
        MAPPER.readTree(Files.readString(file, StandardCharsets.UTF_8)).at("/response/body/items");
    List<G2bBidNotice> list = new ArrayList<>();
    for (JsonNode item : items) {
      Map<String, String> fields = new LinkedHashMap<>();
      item.fields()
          .forEachRemaining(
              e -> fields.put(e.getKey(), e.getValue().isNull() ? null : e.getValue().asText()));
      list.add(new G2bBidNotice(fields, item.toString()));
    }
    return list;
  }

  private static G2bBidNotice find(Path file, String bidNo, String ord) throws IOException {
    return load(file).stream()
        .filter(n -> bidNo.equals(n.bidNtceNo()) && ord.equals(n.bidNtceOrd()))
        .findFirst()
        .orElseThrow();
  }

  /** 샘플 원문 값을 strip한 기대값 (비면 null). */
  private static String t(G2bBidNotice n, String key) {
    String v = n.fields().get(key);
    if (v == null || v.strip().isEmpty()) {
      return null;
    }
    return v.strip();
  }

  private static Map<String, String> required() {
    Map<String, String> fields = new LinkedHashMap<>();
    fields.put("bidNtceNo", "R26BK00000001");
    fields.put("bidNtceOrd", "000");
    fields.put("bidNtceNm", "테스트 공고");
    return fields;
  }

  private static G2bBidNotice synthetic(Map<String, String> fields) {
    return new G2bBidNotice(fields, "{}");
  }

  private static LocalDateTime dt(String iso) {
    return LocalDateTime.parse(iso);
  }

  // ---- 1 ----
  @Test
  void 샘플_정상_공고는_칼럼_전체가_기대값과_같다() throws IOException {
    // Given
    G2bBidNotice n = find(ONE_BID, "R26BK01736987", "000");
    CleanedBidNotice expected =
        new CleanedBidNotice(
            "R26BK01736987",
            "000",
            t(n, "ntceKindNm"),
            false,
            null,
            t(n, "bidNtceNm"),
            t(n, "dminsttCd"),
            t(n, "dminsttNm"),
            t(n, "ntceInsttCd"),
            t(n, "ntceInsttNm"),
            1401818182L,
            1553562760L,
            dt("2026-09-21T08:26:45"),
            dt("2026-10-20T10:00:00"),
            dt("2026-10-20T11:00:00"),
            t(n, "rgstDt") == null ? null : dt(t(n, "rgstDt").replace(' ', 'T')),
            t(n, "cntrctCnclsMthdNm"),
            "낙030005",
            t(n, "sucsfbidMthdNm"),
            t(n, "pubPrcrmntClsfcNo"),
            t(n, "pubPrcrmntClsfcNm"),
            t(n, "pubPrcrmntLrgClsfcNm"),
            t(n, "pubPrcrmntMidClsfcNm"),
            t(n, "bidNtceDtlUrl"),
            n.rawJson());

    // When
    CleanedBidNotice actual = cleaner.clean(n);

    // Then
    assertThat(actual).isEqualTo(expected);
  }

  // ---- 2 ----
  @Test
  void 변경공고_001은_바뀐_마감일시와_등록일시를_담는다() throws IOException {
    // Given
    G2bBidNotice n = find(ONE_BID, "R26BK01736987", "001");

    // When
    CleanedBidNotice actual = cleaner.clean(n);

    // Then
    assertThat(actual.closeAt()).isEqualTo(dt("2026-11-11T10:00:00"));
    assertThat(actual.registeredAt()).isEqualTo(dt("2026-10-16T11:26:20"));
  }

  // ---- 3 ----
  @Test
  void 직찰공고는_입찰마감이_비면_개찰일시로_대체한다() throws IOException {
    // Given
    G2bBidNotice n = find(DAY_100, "R26BK01774551", "000");

    // When
    CleanedBidNotice actual = cleaner.clean(n);

    // Then
    assertThat(actual.closeAt()).isEqualTo(dt("2026-11-04T14:30:00"));
    assertThat(actual.openAt()).isEqualTo(dt("2026-11-04T14:30:00"));
  }

  // ---- 4 ----
  @Test
  void 취소공고도_입찰마감이_비면_개찰일시로_대체한다() throws IOException {
    // Given
    G2bBidNotice n = find(DAY_100, "R26BK01766517", "002");

    // When
    CleanedBidNotice actual = cleaner.clean(n);

    // Then
    assertThat(actual.closeAt()).isEqualTo(dt("2026-10-23T18:00:00"));
    assertThat(actual.openAt()).isEqualTo(dt("2026-10-23T18:00:00"));
  }

  // ---- 5 ----
  @Test
  void 입찰마감이_형식오류여도_개찰일시로_대체한다() {
    // Given
    Map<String, String> fields = required();
    fields.put("bidClseDt", "abc");
    fields.put("opengDt", "2026-11-04 14:30:00");

    // When
    CleanedBidNotice actual = cleaner.clean(synthetic(fields));

    // Then
    assertThat(actual.closeAt()).isEqualTo(dt("2026-11-04T14:30:00"));
    assertThat(actual.openAt()).isEqualTo(dt("2026-11-04T14:30:00"));
  }

  @Test
  void 입찰마감과_개찰일시가_모두_비면_둘다_null이고_조립은_성공한다() {
    // Given
    Map<String, String> fields = required();
    fields.put("bidClseDt", "");
    fields.put("opengDt", "");

    // When
    CleanedBidNotice actual = cleaner.clean(synthetic(fields));

    // Then
    assertThat(actual.closeAt()).isNull();
    assertThat(actual.openAt()).isNull();
    assertThat(actual.hasRequired()).isTrue();
  }

  // ---- 6 ----
  @Test
  void 재공고는_isRenotice가_true이고_이전_공고번호를_담는다() throws IOException {
    // Given
    G2bBidNotice n = find(DAY_100, "R26BK01774187", "000");

    // When
    CleanedBidNotice actual = cleaner.clean(n);

    // Then
    assertThat(actual.isRenotice()).isTrue();
    assertThat(actual.prevBidNo()).isEqualTo("R26BK01752222");
  }

  // ---- 7 ----
  static Stream<Arguments> reNtceYnValues() {
    return Stream.of(
        Arguments.of(" N ", false),
        Arguments.of("Y", true),
        Arguments.of("", null),
        Arguments.of("y", null),
        Arguments.of(null, null)); // null = 키 없음
  }

  @ParameterizedTest(name = "reNtceYn={0} -> {1}")
  @MethodSource("reNtceYnValues")
  void reNtceYn은_trim_뒤_정확히_Y_N만_변환하고_그_밖은_null이다(String raw, Boolean expected) {
    // Given
    Map<String, String> fields = required();
    if (raw != null) {
      fields.put("reNtceYn", raw);
    }

    // When
    CleanedBidNotice actual = cleaner.clean(synthetic(fields));

    // Then
    assertThat(actual.isRenotice()).isEqualTo(expected);
  }

  // ---- 8 ----
  static Stream<Arguments> missingRequired() {
    List<Arguments> list = new ArrayList<>();
    for (String key : new String[] {"bidNtceNo", "bidNtceOrd", "bidNtceNm"}) {
      list.add(Arguments.of(key, "키 없음", null));
      list.add(Arguments.of(key, "빈 문자열", ""));
      list.add(Arguments.of(key, "공백뿐", "  "));
    }
    return list.stream();
  }

  @ParameterizedTest(name = "{0} {1}")
  @MethodSource("missingRequired")
  void 필수값이_하나라도_비면_hasRequired는_false이고_예외는_없다(String key, String label, String value) {
    // Given
    Map<String, String> fields = required();
    if (value == null) {
      fields.remove(key);
    } else {
      fields.put(key, value);
    }

    // When
    CleanedBidNotice[] result = new CleanedBidNotice[1];
    assertThatCode(() -> result[0] = cleaner.clean(synthetic(fields))).doesNotThrowAnyException();

    // Then
    assertThat(result[0].hasRequired()).isFalse();
  }

  @Test
  void 필수값_셋이_모두_있으면_hasRequired는_true다() {
    // Given
    G2bBidNotice n = synthetic(required());

    // When
    CleanedBidNotice actual = cleaner.clean(n);

    // Then
    assertThat(actual.hasRequired()).isTrue();
  }

  // ---- 9 ----
  @Test
  void 필수값_3개만_있어도_조립되고_나머지_칼럼은_모두_null이다() {
    // Given
    G2bBidNotice n = synthetic(required());
    CleanedBidNotice expected =
        new CleanedBidNotice(
            "R26BK00000001",
            "000",
            null,
            null,
            null,
            "테스트 공고",
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            "{}");

    // When
    CleanedBidNotice actual = cleaner.clean(n);

    // Then
    assertThat(actual).isEqualTo(expected);
  }

  // ---- 10 ----
  @ParameterizedTest(name = "rawJson=[{0}]")
  @MethodSource("rawJsonValues")
  void rawJson은_입력_원문_그대로_담긴다(String raw) {
    // Given
    G2bBidNotice n = new G2bBidNotice(required(), raw);

    // When
    CleanedBidNotice actual = cleaner.clean(n);

    // Then
    assertThat(actual.rawJson()).isEqualTo(raw);
  }

  static Stream<Arguments> rawJsonValues() throws IOException {
    return Stream.of(
        Arguments.of(""),
        Arguments.of("  "),
        Arguments.of(find(ONE_BID, "R26BK01736987", "000").rawJson()));
  }

  @Test
  void 칼럼_길이를_넘는_301자_공고명도_자르지_않는다() {
    // Given
    String longTitle = "가".repeat(301);
    Map<String, String> fields = required();
    fields.put("bidNtceNm", longTitle);

    // When
    CleanedBidNotice actual = cleaner.clean(synthetic(fields));

    // Then
    assertThat(actual.title()).isEqualTo(longTitle);
  }

  // ---- 11 ----
  @Test
  void 샘플_100건은_모두_예외없이_조립되고_마감이_빈_15건은_마감이_개찰과_같다() throws IOException {
    // Given
    List<G2bBidNotice> notices = load(DAY_100);
    assertThat(notices).hasSize(100);

    // When
    List<CleanedBidNotice> cleaned = new ArrayList<>();
    for (G2bBidNotice n : notices) {
      assertThatCode(() -> cleaned.add(cleaner.clean(n))).doesNotThrowAnyException();
    }

    // Then
    assertThat(cleaned).hasSize(100);
    int emptyClose = 0;
    for (int i = 0; i < notices.size(); i++) {
      String close = notices.get(i).fields().get("bidClseDt");
      if (close == null || close.strip().isEmpty()) {
        emptyClose++;
        assertThat(cleaned.get(i).closeAt()).isEqualTo(cleaned.get(i).openAt());
      }
    }
    assertThat(emptyClose).isEqualTo(15);
  }
}
