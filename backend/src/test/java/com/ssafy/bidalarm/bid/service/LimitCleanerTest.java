package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.ssafy.bidalarm.bid.domain.CleanedLicenseLimit;
import com.ssafy.bidalarm.bid.domain.CleanedLimits;
import com.ssafy.bidalarm.bid.domain.CleanedRegionLimit;
import com.ssafy.bidalarm.global.client.G2bClientProperties;
import com.ssafy.bidalarm.global.client.G2bLimitClient;
import com.ssafy.bidalarm.global.client.G2bRetryPolicy;
import com.ssafy.bidalarm.global.client.RetryCounter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TimeZone;
import java.util.stream.Stream;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/** FR-DATA-07.3 지역·면허 제한 정제. 샘플은 docs/samples 실제 응답을 진짜 Client로 읽는다. */
class LimitCleanerTest {

  private static final Path DIR = Path.of("..", "docs", "samples", "bid");
  private static final String RGST = "2026-10-16 08:23:11";

  private final LimitCleaner cleaner = new LimitCleaner();
  private final TimeZone originalZone = TimeZone.getDefault();

  @AfterEach
  void restoreTimeZone() {
    TimeZone.setDefault(originalZone);
  }

  private static String sample(String name) throws IOException {
    return Files.readString(DIR.resolve(name), StandardCharsets.UTF_8);
  }

  private static CollectedLimits sampleLimits() throws IOException {
    RestClient.Builder builder = RestClient.builder();
    MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    String[][] calls = {
      {"getBidPblancListInfoPrtcptPsblRgn", "1", "PrtcptPsblRgn__20261016-day-p1"},
      {"getBidPblancListInfoPrtcptPsblRgn", "2", "PrtcptPsblRgn__20261016-day-p2"},
      {"getBidPblancListInfoLicenseLimit", "1", "LicenseLimit__20261016-day-p1"},
      {"getBidPblancListInfoLicenseLimit", "2", "LicenseLimit__20261016-day-p2"},
    };
    for (String[] c : calls) {
      server
          .expect(requestTo(Matchers.containsString("/" + c[0] + "?")))
          .andExpect(queryParam("pageNo", c[1]))
          .andRespond(
              withSuccess(
                  sample("getBidPblancListInfo" + c[2] + ".json"), MediaType.APPLICATION_JSON));
    }
    G2bLimitClient real = new G2bLimitClient(builder, G2bClientProperties.defaults(), "test-key");
    return new LimitListCollector(real, new G2bRetryPolicy(d -> {}))
        .collect("202610160000", "202610162359", new RetryCounter());
  }

  private static Map<String, String> region(String no, String ord, String sno, String name) {
    Map<String, String> m = new HashMap<>();
    m.put("bidNtceNo", no);
    m.put("bidNtceOrd", ord);
    m.put("lmtSno", sno);
    m.put("prtcptPsblRgnNm", name);
    m.put("rgstDt", RGST);
    m.put("bsnsDivNm", "용역");
    return m;
  }

  private static Map<String, String> license(
      String no, String ord, String grp, String sno, String lcnsLmtNm) {
    Map<String, String> m = new HashMap<>();
    m.put("bidNtceNo", no);
    m.put("bidNtceOrd", ord);
    m.put("lmtGrpNo", grp);
    m.put("lmtSno", sno);
    m.put("lcnsLmtNm", lcnsLmtNm);
    m.put("permsnIndstrytyList", "");
    m.put("rgstDt", RGST);
    m.put("bsnsDivNm", "용역");
    return m;
  }

  private static Map<String, String> license(String lcnsLmtNm) {
    return license("R1", "000", "1", "1", lcnsLmtNm);
  }

  private CleanedLimits cleanRegions(List<Map<String, String>> regions) {
    return cleaner.clean(new CollectedLimits(regions, List.of(), 1));
  }

  private CleanedLimits cleanLicenses(List<Map<String, String>> licenses) {
    return cleaner.clean(new CollectedLimits(List.of(), licenses, 1));
  }

  private CleanedLicenseLimit cleanOneLicense(Map<String, String> row) {
    return cleanLicenses(List.of(row)).licenses().get(0);
  }

  private static Map<String, String> sampleLicense(
      CollectedLimits c, String no, String ord, String grp, String sno) {
    return c.licenses().stream()
        .filter(
            r ->
                no.equals(r.get("bidNtceNo"))
                    && ord.equals(r.get("bidNtceOrd"))
                    && grp.equals(r.get("lmtGrpNo"))
                    && sno.equals(r.get("lmtSno")))
        .findFirst()
        .orElseThrow();
  }

  // 1
  @Test
  void 샘플_전체를_정제하면_용역_지역_424행_면허_722행이고_필수값_없는_행과_이상한_코드가_없다() throws IOException {
    // Given
    CollectedLimits collected = sampleLimits();

    // When
    CleanedLimits result = cleaner.clean(collected);

    // Then
    assertThat(result.regions()).hasSize(424);
    assertThat(result.licenses()).hasSize(722);
    assertThat(result.regions()).allMatch(CleanedRegionLimit::hasRequired);
    assertThat(result.licenses()).allMatch(CleanedLicenseLimit::hasRequired);
    assertThat(result.licenses())
        .extracting(CleanedLicenseLimit::licenseCode)
        .allMatch(code -> code != null && code.matches("[0-9]{4}"));
  }

  // 2
  @Test
  void 업무_구분이_용역인_지역_행만_남는다() {
    // Given
    String[] divisions = {"용역", " 용역 ", "물품", "공사", "", null};
    List<Map<String, String>> rows = new ArrayList<>();
    for (int i = 0; i < divisions.length; i++) {
      Map<String, String> row = region("R1", "000", String.valueOf(i + 1), "서울특별시");
      row.put("bsnsDivNm", divisions[i]);
      rows.add(row);
    }
    rows.get(5).remove("bsnsDivNm");

    // When
    CleanedLimits result = cleanRegions(rows);

    // Then
    assertThat(result.regions()).extracting(CleanedRegionLimit::limitNo).containsExactly(1, 2);
  }

  // 2
  @Test
  void 업무_구분이_용역인_면허_행만_남는다() {
    // Given
    String[] divisions = {"용역", " 용역 ", "물품", "공사", "", null};
    List<Map<String, String>> rows = new ArrayList<>();
    for (int i = 0; i < divisions.length; i++) {
      Map<String, String> row = license("R1", "000", "1", String.valueOf(i + 1), "정보통신공사업/0036");
      row.put("bsnsDivNm", divisions[i]);
      rows.add(row);
    }
    rows.get(5).remove("bsnsDivNm");

    // When
    CleanedLimits result = cleanLicenses(rows);

    // Then
    assertThat(result.licenses()).extracting(CleanedLicenseLimit::limitNo).containsExactly(1, 2);
  }

  // 3
  @Test
  void 지역_행은_공고번호_차수_순번_이름_등록시각으로_조립된다() throws IOException {
    // Given
    CollectedLimits collected = sampleLimits();

    // When
    CleanedLimits result = cleaner.clean(collected);

    // Then
    assertThat(result.regions())
        .filteredOn(
            r ->
                "R26BK01773383".equals(r.bidNo())
                    && "000".equals(r.bidOrd())
                    && Integer.valueOf(1).equals(r.limitNo()))
        .singleElement()
        .satisfies(
            r -> {
              assertThat(r.regionName()).isEqualTo("부산광역시");
              assertThat(r.registeredAt()).isEqualTo(LocalDateTime.of(2026, 10, 16, 8, 23, 11));
            });
  }

  // 4
  @Test
  void 면허_행은_묶음_순번_코드_이름_대신_인정하는_업종으로_조립된다() throws IOException {
    // Given
    CollectedLimits collected = sampleLimits();

    // When
    CleanedLimits result = cleaner.clean(collected);

    // Then
    assertThat(result.licenses())
        .filteredOn(
            l ->
                "R26BK01773383".equals(l.bidNo())
                    && "000".equals(l.bidOrd())
                    && Integer.valueOf(1).equals(l.groupNo())
                    && Integer.valueOf(1).equals(l.limitNo()))
        .singleElement()
        .satisfies(
            l -> {
              assertThat(l.licenseCode()).isEqualTo("1257");
              assertThat(l.permittedIndustries()).isEqualTo("[폐기물종합처분업/1143]");
            });
  }

  // 4
  @Test
  void 대신_인정하는_업종_667자는_받은_그대로_남는다() throws IOException {
    // Given
    CollectedLimits collected = sampleLimits();
    String raw =
        sampleLicense(collected, "R26BK01760535", "003", "2", "3").get("permsnIndstrytyList");

    // When
    CleanedLimits result = cleaner.clean(collected);

    // Then
    assertThat(raw).hasSize(667);
    assertThat(result.licenses())
        .filteredOn(
            l ->
                "R26BK01760535".equals(l.bidNo())
                    && "003".equals(l.bidOrd())
                    && Integer.valueOf(2).equals(l.groupNo())
                    && Integer.valueOf(3).equals(l.limitNo()))
        .singleElement()
        .extracting(CleanedLicenseLimit::permittedIndustries)
        .isEqualTo(raw);
  }

  // 4
  @Test
  void 대신_인정하는_업종이_빈_문자열이면_NULL이다() throws IOException {
    // Given
    CollectedLimits collected = sampleLimits();

    // When
    CleanedLimits result = cleaner.clean(collected);

    // Then
    assertThat(sampleLicense(collected, "R26BK01773383", "000", "2", "3"))
        .containsEntry("permsnIndstrytyList", "");
    assertThat(result.licenses())
        .filteredOn(
            l ->
                "R26BK01773383".equals(l.bidNo())
                    && "000".equals(l.bidOrd())
                    && Integer.valueOf(2).equals(l.groupNo())
                    && Integer.valueOf(3).equals(l.limitNo()))
        .singleElement()
        .extracting(CleanedLicenseLimit::permittedIndustries)
        .isNull();
  }

  // 5
  static Stream<Arguments> 슬래시_경계() {
    return Stream.of(
        Arguments.of(
            "공공하수도 관리대행업(공공하수도-10,000㎥/일 이상)/7437", "7437", "공공하수도 관리대행업(공공하수도-10,000㎥/일 이상)"),
        Arguments.of("정보통신공사업/0036", "0036", "정보통신공사업"),
        Arguments.of("/9999", "9999", null));
  }

  @ParameterizedTest
  @MethodSource("슬래시_경계")
  void 면허_이름은_마지막_슬래시에서_코드와_이름으로_나뉜다(String raw, String code, String name) {
    // Given
    Map<String, String> row = license(raw);

    // When
    CleanedLicenseLimit result = cleanOneLicense(row);

    // Then
    assertThat(result.licenseCode()).isEqualTo(code);
    assertThat(result.licenseName()).isEqualTo(name);
  }

  // 6
  @ParameterizedTest
  @ValueSource(strings = {"가나다", "가나다/", "가나다/12", "가나다/12345"})
  void 코드가_숫자_4자리가_아니면_코드는_NULL이고_이름은_받은_글자_그대로다(String raw) {
    // Given
    Map<String, String> row = license(raw);

    // When
    CleanedLicenseLimit result = cleanOneLicense(row);

    // Then
    assertThat(result.licenseCode()).isNull();
    assertThat(result.licenseName()).isEqualTo(raw);
    assertThat(result.hasRequired()).isTrue();
  }

  // 7
  @Test
  void 코드_앞뒤_공백은_지우고_본다() {
    // Given
    Map<String, String> row = license("가나다/ 0036 ");

    // When
    CleanedLicenseLimit result = cleanOneLicense(row);

    // Then
    assertThat(result.licenseCode()).isEqualTo("0036");
    assertThat(result.licenseName()).isEqualTo("가나다");
  }

  // 7
  @ParameterizedTest
  @ValueSource(strings = {"", "KEY_MISSING", "VALUE_NULL"})
  void 면허_이름이_빈_값이거나_없으면_코드와_이름이_NULL이고_행은_남는다(String kind) {
    // Given
    Map<String, String> row = license("x");
    if (kind.equals("KEY_MISSING")) {
      row.remove("lcnsLmtNm");
    } else if (kind.equals("VALUE_NULL")) {
      row.put("lcnsLmtNm", null);
    } else {
      row.put("lcnsLmtNm", kind);
    }

    // When
    CleanedLimits result = cleanLicenses(List.of(row));

    // Then
    assertThat(result.licenses()).hasSize(1);
    CleanedLicenseLimit only = result.licenses().get(0);
    assertThat(only.licenseCode()).isNull();
    assertThat(only.licenseName()).isNull();
    assertThat(only.hasRequired()).isTrue();
  }

  // 8
  @ParameterizedTest
  @ValueSource(strings = {"bidNtceNo", "bidNtceOrd", "lmtSno"})
  void 지역의_공고번호_차수_순번이_비어_있으면_필수값_없음으로_남고_정상_행은_그대로다(String field) {
    // Given
    Map<String, String> bad = region("R1", "000", "1", "서울특별시");
    bad.put(field, "");
    Map<String, String> good = region("R2", "000", "2", "부산광역시");

    // When
    CleanedLimits result = cleanRegions(List.of(bad, good));

    // Then
    assertThat(result.regions()).hasSize(2);
    assertThat(result.regions().get(0).hasRequired()).isFalse();
    CleanedRegionLimit ok = result.regions().get(1);
    assertThat(ok.hasRequired()).isTrue();
    assertThat(ok.bidNo()).isEqualTo("R2");
    assertThat(ok.limitNo()).isEqualTo(2);
    assertThat(ok.regionName()).isEqualTo("부산광역시");
  }

  // 8
  @ParameterizedTest
  @ValueSource(strings = {"bidNtceNo", "bidNtceOrd", "lmtSno"})
  void 지역의_공고번호_차수_순번이_null이면_필수값_없음이고_예외가_없다(String field) {
    // Given
    Map<String, String> bad = region("R1", "000", "1", "서울특별시");
    bad.put(field, null);
    Map<String, String> good = region("R2", "000", "2", "부산광역시");

    // When
    CleanedLimits[] holder = new CleanedLimits[1];
    assertThatCode(() -> holder[0] = cleanRegions(List.of(bad, good))).doesNotThrowAnyException();

    // Then
    assertThat(holder[0].regions()).hasSize(2);
    assertThat(holder[0].regions().get(0).hasRequired()).isFalse();
    assertThat(holder[0].regions().get(1).hasRequired()).isTrue();
  }

  // 8
  @Test
  void 지역의_받은_공고번호는_다른_칸이_비어도_남아_있다() {
    // Given
    Map<String, String> bad = region("R1", "000", "1", "서울특별시");
    bad.put("lmtSno", "");

    // When
    CleanedLimits result = cleanRegions(List.of(bad));

    // Then
    assertThat(result.regions()).hasSize(1);
    assertThat(result.regions().get(0).bidNo()).isEqualTo("R1");
    assertThat(result.regions().get(0).hasRequired()).isFalse();
  }

  // 8
  @ParameterizedTest
  @ValueSource(strings = {"가", "99999999999"})
  void 지역의_순번이_숫자가_아니거나_정수_범위를_넘으면_필수값_없음이고_예외가_없다(String sno) {
    // Given
    Map<String, String> bad = region("R1", "000", sno, "서울특별시");
    Map<String, String> good = region("R2", "000", "2", "부산광역시");

    // When
    CleanedLimits[] holder = new CleanedLimits[1];
    assertThatCode(() -> holder[0] = cleanRegions(List.of(bad, good))).doesNotThrowAnyException();

    // Then
    assertThat(holder[0].regions()).hasSize(2);
    assertThat(holder[0].regions().get(0).hasRequired()).isFalse();
    assertThat(holder[0].regions().get(1).hasRequired()).isTrue();
  }

  // 8
  @Test
  void 지역_이름이_비어_있으면_NULL로_남고_정상이다() {
    // Given
    Map<String, String> row = region("R1", "000", "1", "");

    // When
    CleanedLimits result = cleanRegions(List.of(row));

    // Then
    assertThat(result.regions()).hasSize(1);
    assertThat(result.regions().get(0).regionName()).isNull();
    assertThat(result.regions().get(0).hasRequired()).isTrue();
  }

  // 9
  @ParameterizedTest
  @ValueSource(strings = {"bidNtceNo", "bidNtceOrd", "lmtGrpNo", "lmtSno"})
  void 면허의_공고번호_차수_묶음_순번이_비어_있으면_필수값_없음으로_남고_정상_행은_그대로다(String field) {
    // Given
    Map<String, String> bad = license("R1", "000", "1", "1", "정보통신공사업/0036");
    bad.put(field, "");
    Map<String, String> good = license("R2", "000", "1", "2", "정보통신공사업/0036");

    // When
    CleanedLimits result = cleanLicenses(List.of(bad, good));

    // Then
    assertThat(result.licenses()).hasSize(2);
    assertThat(result.licenses().get(0).hasRequired()).isFalse();
    CleanedLicenseLimit ok = result.licenses().get(1);
    assertThat(ok.hasRequired()).isTrue();
    assertThat(ok.bidNo()).isEqualTo("R2");
    assertThat(ok.groupNo()).isEqualTo(1);
    assertThat(ok.limitNo()).isEqualTo(2);
    assertThat(ok.licenseCode()).isEqualTo("0036");
  }

  // 9
  @ParameterizedTest
  @ValueSource(strings = {"lmtGrpNo", "lmtSno"})
  void 면허의_묶음이나_순번이_숫자가_아니면_필수값_없음이고_예외가_없다(String field) {
    // Given
    Map<String, String> bad = license("R1", "000", "1", "1", "정보통신공사업/0036");
    bad.put(field, "가");
    Map<String, String> good = license("R2", "000", "1", "2", "정보통신공사업/0036");

    // When
    CleanedLimits[] holder = new CleanedLimits[1];
    assertThatCode(() -> holder[0] = cleanLicenses(List.of(bad, good))).doesNotThrowAnyException();

    // Then
    assertThat(holder[0].licenses()).hasSize(2);
    assertThat(holder[0].licenses().get(0).bidNo()).isEqualTo("R1");
    assertThat(holder[0].licenses().get(0).hasRequired()).isFalse();
    assertThat(holder[0].licenses().get(1).hasRequired()).isTrue();
  }

  // 10
  @Test
  void 등록_시각이_틀리면_그_칸만_NULL이고_행은_정상이다() {
    // Given
    Map<String, String> regionRow = region("R1", "000", "1", "서울특별시");
    regionRow.put("rgstDt", "2026-13-01 00:00:00");
    Map<String, String> licenseRow = license("R1", "000", "1", "1", "정보통신공사업/0036");
    licenseRow.put("rgstDt", "2026-13-01 00:00:00");

    // When
    CleanedLimits result =
        cleaner.clean(new CollectedLimits(List.of(regionRow), List.of(licenseRow), 2));

    // Then
    assertThat(result.regions()).hasSize(1);
    assertThat(result.regions().get(0).registeredAt()).isNull();
    assertThat(result.regions().get(0).hasRequired()).isTrue();
    assertThat(result.regions().get(0).regionName()).isEqualTo("서울특별시");
    assertThat(result.licenses()).hasSize(1);
    assertThat(result.licenses().get(0).registeredAt()).isNull();
    assertThat(result.licenses().get(0).hasRequired()).isTrue();
    assertThat(result.licenses().get(0).licenseCode()).isEqualTo("0036");
  }

  // 10
  @Test
  void 시스템_시간대가_UTC여도_등록_시각이_같다() {
    // Given
    TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
    Map<String, String> regionRow = region("R1", "000", "1", "서울특별시");
    Map<String, String> licenseRow = license("R1", "000", "1", "1", "정보통신공사업/0036");

    // When
    CleanedLimits result =
        cleaner.clean(new CollectedLimits(List.of(regionRow), List.of(licenseRow), 2));

    // Then
    LocalDateTime expected = LocalDateTime.of(2026, 10, 16, 8, 23, 11);
    assertThat(result.regions().get(0).registeredAt()).isEqualTo(expected);
    assertThat(result.licenses().get(0).registeredAt()).isEqualTo(expected);
  }
}
