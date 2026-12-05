package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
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
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.dao.DataAccessException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/** FR-DATA-07.4 지역·면허 제한 저장. H2(MySQL 모드) 통합 테스트, 고정 시계(KST). 커밋하므로 앞뒤로 지운다. */
@SpringBootTest
@ExtendWith(OutputCaptureExtension.class)
class LimitSaverTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final LocalDateTime T0 = LocalDateTime.of(2026, 12, 5, 10, 0);
  private static final LocalDateTime T1 = T0.plusHours(1);
  private static final LocalDateTime RGST = LocalDateTime.of(2026, 10, 16, 8, 23, 11);
  private static final Path DIR = Path.of("..", "docs", "samples", "bid");

  static class MutableClock extends Clock {
    private Instant now;

    void setKst(LocalDateTime kst) {
      this.now = kst.atZone(KST).toInstant();
    }

    @Override
    public ZoneId getZone() {
      return KST;
    }

    @Override
    public Clock withZone(ZoneId zone) {
      return this;
    }

    @Override
    public Instant instant() {
      return now;
    }
  }

  @TestConfiguration
  static class FixedClockConfig {
    @Bean
    @Primary
    MutableClock testClock() {
      return new MutableClock();
    }
  }

  @Autowired LimitSaver saver;
  @Autowired MutableClock clock;
  @Autowired DataSource dataSource;

  JdbcTemplate jdbc;

  @BeforeEach
  void setUp() {
    jdbc = new JdbcTemplate(dataSource);
    clean();
    clock.setKst(T0);
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM bid_region_limit");
    jdbc.update("DELETE FROM bid_license_limit");
  }

  // ---- 도우미 ----

  private static CleanedRegionLimit region(String no, String ord, Integer sno, String name) {
    return new CleanedRegionLimit(no, ord, sno, name, RGST);
  }

  private static CleanedLicenseLimit license(
      String no, String ord, Integer grp, Integer sno, String code, String name, String perm) {
    return new CleanedLicenseLimit(no, ord, grp, sno, code, name, perm, RGST);
  }

  private static CleanedLicenseLimit license(String no, String ord, String name) {
    return license(no, ord, 1, 1, "1234", name, "대신 A");
  }

  private static CleanedLimits regions(CleanedRegionLimit... rows) {
    return new CleanedLimits(List.of(rows), List.of());
  }

  private static CleanedLimits licenses(CleanedLicenseLimit... rows) {
    return new CleanedLimits(List.of(), List.of(rows));
  }

  private static CleanedLimits both(
      List<CleanedRegionLimit> regions, List<CleanedLicenseLimit> licenses) {
    return new CleanedLimits(regions, licenses);
  }

  private static String sample(String name) throws IOException {
    return Files.readString(DIR.resolve(name), StandardCharsets.UTF_8);
  }

  private static CleanedLimits sampleLimits() throws IOException {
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
    CollectedLimits collected =
        new LimitListCollector(real, new G2bRetryPolicy(d -> {}))
            .collect("202610160000", "202610162359", new RetryCounter());
    return new LimitCleaner().clean(collected);
  }

  private List<Map<String, Object>> regionRows(String bidNo) {
    return jdbc.queryForList(
        "SELECT * FROM bid_region_limit WHERE bid_no = ? ORDER BY bid_ord, limit_no", bidNo);
  }

  private List<Map<String, Object>> licenseRows(String bidNo) {
    return jdbc.queryForList(
        "SELECT * FROM bid_license_limit WHERE bid_no = ? ORDER BY bid_ord, group_no, limit_no",
        bidNo);
  }

  private List<Map<String, Object>> regionRows(String bidNo, String ord) {
    return jdbc.queryForList(
        "SELECT * FROM bid_region_limit WHERE bid_no = ? AND bid_ord = ? ORDER BY limit_no",
        bidNo,
        ord);
  }

  private List<Object> regionNames(String bidNo, String ord) {
    return regionRows(bidNo, ord).stream().map(r -> r.get("REGION_NAME")).toList();
  }

  private List<Map<String, Object>> allRows() {
    List<Map<String, Object>> all = new ArrayList<>();
    all.addAll(jdbc.queryForList("SELECT * FROM bid_region_limit ORDER BY id"));
    all.addAll(jdbc.queryForList("SELECT * FROM bid_license_limit ORDER BY id"));
    return all;
  }

  private int count(String table) {
    return jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
  }

  private static LocalDateTime at(Map<String, Object> row) {
    return ((java.sql.Timestamp) row.get("COLLECTED_AT")).toLocalDateTime();
  }

  /** 순번이 빈 행이 섞인 목록: R2 000 지역(부산 + 순번 없음), R2 000 면허, R3 000 지역. */
  private static CleanedLimits mixedList() {
    return both(
        List.of(
            region("R2", "000", 1, "부산광역시"),
            region("R2", "000", null, "대구광역시"),
            region("R3", "000", 1, "인천광역시")),
        List.of(license("R2", "000", "면허 B")));
  }

  private void saveOldSeoulGyeonggi() {
    saver.save(regions(region("R2", "000", 1, "서울특별시"), region("R2", "000", 2, "경기도")));
  }

  // ---- 1. 빈 DB에 샘플 ----

  @Test
  void 빈DB에_샘플을_저장하면_지역_424행과_면허_722행이_생긴다() throws IOException {
    saver.save(sampleLimits());

    assertThat(count("bid_region_limit")).isEqualTo(424);
    assertThat(count("bid_license_limit")).isEqualTo(722);
  }

  @Test
  void 빈DB에_샘플을_저장하면_신규_504이고_변경은_0이다() throws IOException {
    LimitSaveResult result = saver.save(sampleLimits());

    assertThat(result.inserted()).isEqualTo(504);
    assertThat(result.updated()).isZero();
  }

  @Test
  void 대신_인정하는_업종_667자가_그대로_저장된다() throws IOException {
    CleanedLimits limits = sampleLimits();
    String longest =
        limits.licenses().stream()
            .map(CleanedLicenseLimit::permittedIndustries)
            .filter(p -> p != null && p.length() == 667)
            .findFirst()
            .orElseThrow();

    saver.save(limits);

    List<String> saved =
        jdbc.queryForList(
            "SELECT permitted_industries FROM bid_license_limit WHERE CHAR_LENGTH(permitted_industries) = 667",
            String.class);
    assertThat(saved).contains(longest);
  }

  // ---- 2. 같은 목록 다시 저장 ----

  @Test
  void 같은_목록을_1시간_뒤_다시_저장하면_신규도_변경도_0이다() throws IOException {
    CleanedLimits limits = sampleLimits();
    saver.save(limits);
    clock.setKst(T1);

    LimitSaveResult again = saver.save(limits);

    assertThat(again.inserted()).isZero();
    assertThat(again.updated()).isZero();
  }

  @Test
  void 같은_목록을_다시_저장해도_행_id와_collected_at이_그대로다() throws IOException {
    CleanedLimits limits = sampleLimits();
    saver.save(limits);
    List<Map<String, Object>> before = allRows();
    clock.setKst(T1);

    saver.save(limits);

    assertThat(allRows()).isEqualTo(before);
  }

  @Test
  void 순서만_뒤집은_목록을_저장하면_신규도_변경도_0이다() throws IOException {
    CleanedLimits limits = sampleLimits();
    saver.save(limits);
    clock.setKst(T1);
    List<CleanedRegionLimit> regions = new ArrayList<>(limits.regions());
    List<CleanedLicenseLimit> licenses = new ArrayList<>(limits.licenses());
    Collections.reverse(regions);
    Collections.reverse(licenses);

    LimitSaveResult again = saver.save(both(regions, licenses));

    assertThat(again.inserted()).isZero();
    assertThat(again.updated()).isZero();
  }

  @Test
  void 순서만_뒤집은_목록을_저장해도_행_id와_collected_at이_그대로다() throws IOException {
    CleanedLimits limits = sampleLimits();
    saver.save(limits);
    List<Map<String, Object>> before = allRows();
    clock.setKst(T1);
    List<CleanedRegionLimit> regions = new ArrayList<>(limits.regions());
    List<CleanedLicenseLimit> licenses = new ArrayList<>(limits.licenses());
    Collections.reverse(regions);
    Collections.reverse(licenses);

    saver.save(both(regions, licenses));

    assertThat(allRows()).isEqualTo(before);
  }

  // ---- 3. 달라진 차수는 통째로 바꾼다 ----

  @Test
  void 서울과_경기가_저장된_차수에_서울만_오면_지역이_1행이_된다() {
    saveOldSeoulGyeonggi();
    clock.setKst(T1);

    saver.save(regions(region("R2", "000", 1, "서울특별시")));

    assertThat(regionNames("R2", "000")).containsExactly("서울특별시");
  }

  @Test
  void 지역_행이_줄어들면_변경_1이다() {
    saveOldSeoulGyeonggi();
    clock.setKst(T1);

    LimitSaveResult result = saver.save(regions(region("R2", "000", 1, "서울특별시")));

    assertThat(result.updated()).isEqualTo(1);
    assertThat(result.inserted()).isZero();
  }

  @Test
  void 지역_행이_늘면_받은_대로_바뀌고_변경_1이다() {
    saver.save(regions(region("R2", "000", 1, "서울특별시")));
    clock.setKst(T1);

    LimitSaveResult result =
        saver.save(regions(region("R2", "000", 1, "서울특별시"), region("R2", "000", 2, "경기도")));

    assertThat(regionNames("R2", "000")).containsExactly("서울특별시", "경기도");
    assertThat(result.updated()).isEqualTo(1);
  }

  @Test
  void 지역_이름이_바뀌면_받은_대로_바뀌고_변경_1이다() {
    saver.save(regions(region("R2", "000", 1, "서울특별시")));
    clock.setKst(T1);

    LimitSaveResult result = saver.save(regions(region("R2", "000", 1, "부산광역시")));

    assertThat(regionNames("R2", "000")).containsExactly("부산광역시");
    assertThat(result.updated()).isEqualTo(1);
  }

  @Test
  void 바뀐_지역_행의_collected_at은_새_시각이다() {
    saver.save(regions(region("R2", "000", 1, "서울특별시")));
    clock.setKst(T1);

    saver.save(regions(region("R2", "000", 1, "부산광역시")));

    assertThat(at(regionRows("R2", "000").get(0))).isEqualTo(T1);
  }

  @Test
  void 대신_인정하는_업종만_바뀌어도_면허는_변경_1이고_받은_대로_바뀐다() {
    saver.save(licenses(license("R2", "000", 1, 1, "1234", "면허 A", "대신 A")));
    clock.setKst(T1);

    LimitSaveResult result =
        saver.save(licenses(license("R2", "000", 1, 1, "1234", "면허 A", "대신 B")));

    assertThat(result.updated()).isEqualTo(1);
    assertThat(
            jdbc.queryForObject(
                "SELECT permitted_industries FROM bid_license_limit WHERE bid_no = 'R2'",
                String.class))
        .isEqualTo("대신 B");
  }

  @Test
  void 바뀐_면허_행의_collected_at은_새_시각이다() {
    saver.save(licenses(license("R2", "000", 1, 1, "1234", "면허 A", "대신 A")));
    clock.setKst(T1);

    saver.save(licenses(license("R2", "000", 1, 1, "1234", "면허 A", "대신 B")));

    assertThat(at(licenseRows("R2").get(0))).isEqualTo(T1);
  }

  @Test
  void 묶음만_다르고_순번이_같은_면허는_2행이_저장된다() {
    saver.save(
        licenses(
            license("R2", "000", 1, 1, "1234", "면허 A", "대신 A"),
            license("R2", "000", 2, 1, "5678", "면허 B", "대신 B")));

    assertThat(licenseRows("R2"))
        .extracting(r -> r.get("GROUP_NO"), r -> r.get("LICENSE_NAME"))
        .containsExactly(tuple(1, "면허 A"), tuple(2, "면허 B"));
  }

  @Test
  void 묶음이_빈_면허_행이_섞인_차수는_건너뜀_1이고_그_차수의_면허는_저장되지_않는다() {
    LimitSaveResult result =
        saver.save(
            licenses(
                license("R2", "000", 1, 1, "1234", "면허 A", "대신 A"),
                license("R2", "000", null, 2, "5678", "면허 B", "대신 B")));

    assertThat(result.skipped()).isEqualTo(1);
    assertThat(licenseRows("R2")).isEmpty();
  }

  // ---- 4. 다른 종류·다른 공고는 건드리지 않는다 ----

  private void saveAAndB() {
    saver.save(
        both(
            List.of(region("A", "000", 1, "서울특별시"), region("B", "000", 1, "경기도")),
            List.of(license("A", "000", "면허 A"), license("B", "000", "면허 B"))));
    clock.setKst(T1);
  }

  private LimitSaveResult saveOnlyARegionChanged() {
    return saver.save(
        both(List.of(region("A", "000", 1, "부산광역시")), List.of(license("A", "000", "면허 A"))));
  }

  @Test
  void 지역만_바뀐_공고의_면허_행은_그대로다() {
    saveAAndB();
    List<Map<String, Object>> before = licenseRows("A");

    saveOnlyARegionChanged();

    assertThat(licenseRows("A")).isEqualTo(before);
  }

  @Test
  void 이번_목록에_없는_공고의_행은_collected_at까지_그대로다() {
    saveAAndB();
    List<Map<String, Object>> regionBefore = regionRows("B");
    List<Map<String, Object>> licenseBefore = licenseRows("B");

    saveOnlyARegionChanged();

    assertThat(regionRows("B")).isEqualTo(regionBefore);
    assertThat(licenseRows("B")).isEqualTo(licenseBefore);
  }

  // ---- 5. 새 차수 ----

  @Test
  void 새_차수_001은_신규로_저장된다() {
    saver.save(regions(region("R26BK01775758", "000", 1, "경상남도 밀양시")));
    clock.setKst(T1);

    LimitSaveResult result = saver.save(regions(region("R26BK01775758", "001", 1, "경상남도")));

    assertThat(result.inserted()).isEqualTo(1);
    assertThat(result.updated()).isZero();
    assertThat(regionNames("R26BK01775758", "001")).containsExactly("경상남도");
  }

  @Test
  void 새_차수가_저장되어도_옛_차수_000_행은_그대로다() {
    saver.save(regions(region("R26BK01775758", "000", 1, "경상남도 밀양시")));
    List<Map<String, Object>> before = regionRows("R26BK01775758", "000");
    clock.setKst(T1);

    saver.save(regions(region("R26BK01775758", "001", 1, "경상남도")));

    assertThat(regionRows("R26BK01775758", "000")).isEqualTo(before);
  }

  // ---- 6. 공고 테이블에 없는 공고번호, 앞 0 코드 ----

  @Test
  void bid_notice에_없는_공고번호의_면허도_저장되고_코드_0036의_앞_0이_남는다() {
    assertThat(count("bid_notice")).isZero();

    saver.save(licenses(license("NOT-IN-NOTICE", "000", 1, 1, "0036", "면허 A", "대신 A")));

    assertThat(
            jdbc.queryForObject(
                "SELECT license_code FROM bid_license_limit WHERE bid_no = 'NOT-IN-NOTICE'",
                String.class))
        .isEqualTo("0036");
  }

  // ---- 7. 필수값이 빈 행 ----

  @Test
  void 공고번호가_빈_행은_건너뛰고_건너뜀은_빈_행_수다() {
    LimitSaveResult result =
        saver.save(regions(region(null, "000", 1, "서울특별시"), region("R1", "000", 1, "경기도")));

    assertThat(result.skipped()).isEqualTo(1);
  }

  @Test
  void 공고번호가_빈_행이_있어도_같은_목록의_정상_행은_저장된다() {
    saver.save(regions(region(null, "000", 1, "서울특별시"), region("R1", "000", 1, "경기도")));

    assertThat(count("bid_region_limit")).isEqualTo(1);
    assertThat(regionNames("R1", "000")).containsExactly("경기도");
  }

  @Test
  void 공고번호가_빈_행은_WARN을_남긴다(CapturedOutput output) {
    saver.save(regions(region(null, "000", 1, "서울특별시"), region("R1", "000", 1, "경기도")));

    assertThat(output.getAll()).contains("WARN");
  }

  @Test
  void 순번이_빈_행이_섞인_차수는_건너뜀이_빈_행_수고_WARN에_공고번호가_든다(CapturedOutput output) {
    saveOldSeoulGyeonggi();

    LimitSaveResult result = saver.save(mixedList());

    assertThat(result.skipped()).isEqualTo(1);
    assertThat(output.getAll()).contains("WARN").contains("R2");
  }

  @Test
  void 순번이_빈_행이_섞인_차수의_지역은_옛_행_그대로다() {
    saveOldSeoulGyeonggi();
    List<Map<String, Object>> before = regionRows("R2", "000");
    clock.setKst(T1);

    saver.save(mixedList());

    assertThat(regionRows("R2", "000")).isEqualTo(before);
  }

  @Test
  void 순번이_빈_행이_섞인_차수가_처음_오면_지역은_저장되지_않는다() {
    saver.save(mixedList());

    assertThat(regionRows("R2", "000")).isEmpty();
  }

  @Test
  void 순번이_빈_행이_섞여도_같은_차수의_면허는_저장된다() {
    saver.save(mixedList());

    assertThat(licenseRows("R2")).hasSize(1);
  }

  @Test
  void 순번이_빈_행이_섞여도_다른_공고_차수의_지역은_저장된다() {
    saver.save(mixedList());

    assertThat(regionNames("R3", "000")).containsExactly("인천광역시");
  }

  // ---- 8. NULL 값 ----

  @Test
  void 면허_코드와_지역_이름이_NULL인_행도_저장된다() {
    saver.save(
        both(
            List.of(region("R1", "000", 1, null)),
            List.of(license("R1", "000", 1, 1, null, "면허 A", null))));

    assertThat(regionRows("R1", "000")).hasSize(1);
    assertThat(regionRows("R1", "000").get(0).get("REGION_NAME")).isNull();
    assertThat(licenseRows("R1")).hasSize(1);
    assertThat(licenseRows("R1").get(0).get("LICENSE_CODE")).isNull();
  }

  @Test
  void NULL이_든_목록을_다시_저장하면_변경은_0이다() {
    CleanedLimits limits =
        both(
            List.of(region("R1", "000", 1, null)),
            List.of(license("R1", "000", 1, 1, null, "면허 A", null)));
    saver.save(limits);
    clock.setKst(T1);

    LimitSaveResult again = saver.save(limits);

    assertThat(again.updated()).isZero();
    assertThat(again.inserted()).isZero();
  }

  // ---- 9. 한 목록에 같은 순번 두 번 ----

  @Test
  void 같은_차수_같은_순번이_두_번_오면_나중_값_1행이_남는다() {
    saver.save(regions(region("R1", "000", 1, "서울특별시"), region("R1", "000", 1, "부산광역시")));

    assertThat(regionNames("R1", "000")).containsExactly("부산광역시");
  }

  @Test
  void 같은_차수_같은_순번이_두_번_와도_신규는_1이다() {
    LimitSaveResult result =
        saver.save(regions(region("R1", "000", 1, "서울특별시"), region("R1", "000", 1, "부산광역시")));

    assertThat(result.inserted()).isEqualTo(1);
  }

  // ---- 10. 한 트랜잭션 ----

  private CleanedLimits tooLongLicenseChange() {
    return both(
        List.of(region("R1", "000", 1, "서울특별시")), List.of(license("R1", "000", "가".repeat(301))));
  }

  private void saveOldForRollback() {
    saver.save(
        both(
            List.of(region("R1", "000", 1, "서울특별시"), region("R1", "000", 2, "경기도")),
            List.of(license("R1", "000", "면허 A"))));
    clock.setKst(T1);
  }

  @Test
  void 면허_이름이_301자면_DB_예외가_나간다() {
    saveOldForRollback();

    assertThatThrownBy(() -> saver.save(tooLongLicenseChange()))
        .isInstanceOf(DataAccessException.class);
  }

  @Test
  void 면허_저장이_예외여도_지역과_면허_모두_옛_행_그대로다() {
    saveOldForRollback();
    List<Map<String, Object>> before = allRows();

    assertThatThrownBy(() -> saver.save(tooLongLicenseChange()))
        .isInstanceOf(DataAccessException.class);

    assertThat(allRows()).isEqualTo(before);
  }
}
