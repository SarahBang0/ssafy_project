package com.ssafy.bidalarm.bid.dto;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.domain.BidStatus;
import com.ssafy.bidalarm.bid.domain.CleanedBidNotice;
import com.ssafy.bidalarm.bid.service.BidNoticeCleaner;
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
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

/** FR-BID-03.2 상세 객체 변환. */
class BidDetailTest {

  private static final Path SAMPLE_DIR = Path.of("..", "docs", "samples", "bid");
  private static final Path ONE_BID =
      SAMPLE_DIR.resolve("getBidPblancListInfoServc__R26BK01736987.json");
  private static final Path DAY_100 =
      SAMPLE_DIR.resolve("getBidPblancListInfoServc__20261016-day-100.json");
  private static final ObjectMapper MAPPER = new ObjectMapper();

  // ---- 도우미 ----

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

  private static CleanedBidNotice cleaned(Path file, String bidNo, String ord) throws IOException {
    G2bBidNotice n =
        load(file).stream()
            .filter(x -> bidNo.equals(x.bidNtceNo()) && ord.equals(x.bidNtceOrd()))
            .findFirst()
            .orElseThrow();
    return new BidNoticeCleaner().clean(n);
  }

  private static BidNotice toNotice(CleanedBidNotice c, BidStatus status) {
    BidNotice n = new BidNotice();
    ReflectionTestUtils.setField(n, "bidNo", c.bidNo());
    ReflectionTestUtils.setField(n, "bidOrd", c.bidOrd());
    ReflectionTestUtils.setField(n, "status", status);
    ReflectionTestUtils.setField(n, "noticeKind", c.noticeKind());
    ReflectionTestUtils.setField(n, "title", c.title());
    ReflectionTestUtils.setField(n, "demandAgencyName", c.demandAgencyName());
    ReflectionTestUtils.setField(n, "noticeAgencyName", c.noticeAgencyName());
    ReflectionTestUtils.setField(n, "estimatedPrice", c.estimatedPrice());
    ReflectionTestUtils.setField(n, "budgetAmount", c.budgetAmount());
    ReflectionTestUtils.setField(n, "closeAt", c.closeAt());
    ReflectionTestUtils.setField(n, "openAt", c.openAt());
    ReflectionTestUtils.setField(n, "contractMethod", c.contractMethod());
    ReflectionTestUtils.setField(n, "awardMethodCode", c.awardMethodCode());
    ReflectionTestUtils.setField(n, "awardMethodName", c.awardMethodName());
    ReflectionTestUtils.setField(n, "detailUrl", c.detailUrl());
    return n;
  }

  private static BidNotice sampleNotice(Path file, String bidNo, String ord) throws IOException {
    return toNotice(cleaned(file, bidNo, ord), BidStatus.ACTIVE);
  }

  private static BidNotice withAwardCode(String code) {
    BidNotice n = new BidNotice();
    ReflectionTestUtils.setField(n, "bidNo", "R26BK00000001");
    ReflectionTestUtils.setField(n, "bidOrd", "000");
    ReflectionTestUtils.setField(n, "title", "테스트 공고");
    ReflectionTestUtils.setField(n, "status", BidStatus.ACTIVE);
    ReflectionTestUtils.setField(n, "awardMethodCode", code);
    return n;
  }

  private static LocalDateTime dt(String iso) {
    return LocalDateTime.parse(iso);
  }

  // ---- 1 ----
  @Test
  void 정상_샘플_공고는_상세_필드가_정제_값과_같다() throws IOException {
    // Given
    CleanedBidNotice c = cleaned(ONE_BID, "R26BK01736987", "001");
    BidNotice notice = toNotice(c, BidStatus.ACTIVE);

    // When
    BidDetail d = BidDetail.from(notice, List.of(), null);

    // Then
    assertThat(d.bidNoticeNo()).isEqualTo("R26BK01736987");
    assertThat(d.bidNoticeOrd()).isEqualTo("001");
    assertThat(d.closeAt()).isEqualTo(dt("2026-11-11T10:00:00"));
    assertThat(d.estimatedPrice()).isEqualTo(1401818182L);
    assertThat(d.budgetAmount()).isEqualTo(1553562760L);
    assertThat(d.contractMethod()).isEqualTo("일반경쟁");
    assertThat(d.awardMethodName()).isEqualTo("협상에의한계약-협상에 의한 낙찰자 결정(SW사업)");
    assertThat(d.status()).isEqualTo("ACTIVE");
    assertThat(d.title()).isEqualTo(c.title());
    assertThat(d.demandAgencyName()).isEqualTo(c.demandAgencyName());
    assertThat(d.noticeAgencyName()).isEqualTo(c.noticeAgencyName());
    assertThat(d.noticeKind()).isEqualTo(c.noticeKind());
    assertThat(d.openAt()).isEqualTo(c.openAt());
  }

  // ---- 2 ----
  @Test
  void 협상낙찰방법_코드만_isNegotiation이_true다() {
    // Given
    BidNotice negotiation = withAwardCode("낙030005");
    BidNotice other = withAwardCode("낙030002");
    BidNotice none = withAwardCode(null);

    // When
    BidDetail a = BidDetail.from(negotiation, List.of(), null);
    BidDetail b = BidDetail.from(other, List.of(), null);
    BidDetail c = BidDetail.from(none, List.of(), null);

    // Then
    assertThat(a.isNegotiation()).isTrue();
    assertThat(b.isNegotiation()).isFalse();
    assertThat(c.isNegotiation()).isFalse();
  }

  // ---- 3 ----
  @Test
  void 추정가격과_배정예산이_1원이면_그대로_담긴다() throws IOException {
    // Given
    BidNotice notice = sampleNotice(DAY_100, "R26BK01774739", "000");

    // When
    BidDetail d = BidDetail.from(notice, List.of(), null);

    // Then
    assertThat(d.estimatedPrice()).isEqualTo(1L);
    assertThat(d.budgetAmount()).isEqualTo(1L);
  }

  // ---- 4 ----
  @Test
  void 선택값이_모두_null이어도_예외없이_해당_칸만_null이다() {
    // Given
    BidNotice notice = withAwardCode(null);

    // When
    BidDetail d = BidDetail.from(notice, List.of(), null);

    // Then
    assertThat(d.demandAgencyName()).isNull();
    assertThat(d.noticeAgencyName()).isNull();
    assertThat(d.contractMethod()).isNull();
    assertThat(d.awardMethodName()).isNull();
    assertThat(d.openAt()).isNull();
    assertThat(d.closeAt()).isNull();
    assertThat(d.noticeKind()).isNull();
    assertThat(d.detailUrl()).isNull();
  }

  // ---- 5 ----
  @Test
  void 직찰_공고는_마감일시와_개찰일시가_같다() throws IOException {
    // Given
    BidNotice notice = sampleNotice(DAY_100, "R26BK01774551", "000");

    // When
    BidDetail d = BidDetail.from(notice, List.of(), null);

    // Then
    assertThat(d.closeAt()).isEqualTo(dt("2026-11-04T14:30:00"));
    assertThat(d.openAt()).isEqualTo(dt("2026-11-04T14:30:00"));
  }

  // ---- 6 ----
  @Test
  void 취소_공고는_status가_CANCELED이고_마감일시는_개찰일시다() throws IOException {
    // Given
    BidNotice notice = toNotice(cleaned(DAY_100, "R26BK01766517", "002"), BidStatus.CANCELED);

    // When
    BidDetail d = BidDetail.from(notice, List.of(), null);

    // Then
    assertThat(d.status()).isEqualTo("CANCELED");
    assertThat(d.closeAt()).isEqualTo(dt("2026-10-23T18:00:00"));
  }

  // ---- 7 ----
  @Test
  void 원문_링크는_g2b_상세_주소이고_공고번호와_차수를_담는다() throws IOException {
    // Given
    BidNotice notice = sampleNotice(ONE_BID, "R26BK01736987", "001");

    // When
    BidDetail d = BidDetail.from(notice, List.of(), null);

    // Then
    assertThat(d.detailUrl())
        .startsWith("https://www.g2b.go.kr/link/PNPE027_01/single/")
        .contains("bidPbancNo=R26BK01736987")
        .contains("bidPbancOrd=001");
  }

  // ---- 8 ----
  @Test
  void 첨부와_기준시각은_받은_그대로_담기고_관심공고_메모는_기본값이다() {
    // Given
    List<BidAttachment> files =
        List.of(
            new BidAttachment("제안요청서.hwp", "https://example.com/a"),
            new BidAttachment("공고문.pdf", "https://example.com/b"));
    LocalDateTime collectedAt = dt("2026-12-03T10:00:00");

    // When
    BidDetail d = BidDetail.from(withAwardCode(null), files, collectedAt);

    // Then
    assertThat(d.attachments()).containsExactlyElementsOf(files);
    assertThat(d.collectedAt()).isEqualTo(collectedAt);
    assertThat(d.watched()).isFalse();
    assertThat(d.memo()).isNull();
  }

  // ---- 9 ----
  @Test
  void 첨부가_비어_있고_기준시각이_null이면_빈_목록과_null이다() {
    // Given
    BidNotice notice = withAwardCode(null);

    // When
    BidDetail d = BidDetail.from(notice, List.of(), null);

    // Then
    assertThat(d.attachments()).isNotNull().isEmpty();
    assertThat(d.collectedAt()).isNull();
  }

  // ---- FR-BID-03.17 ----
  @Test
  void 공고일시가_있으면_noticedAt에_그대로_담긴다() {
    // Given
    BidNotice notice = withAwardCode(null);
    ReflectionTestUtils.setField(notice, "noticedAt", dt("2026-12-05T14:00:00"));

    // When
    BidDetail d = BidDetail.from(notice, List.of(), null);

    // Then
    assertThat(d.noticedAt()).isEqualTo(dt("2026-12-05T14:00:00"));
  }

  @Test
  void 공고일시가_null이면_noticedAt만_null이고_다른_칸은_그대로다() {
    // Given
    BidNotice notice = withAwardCode(null);
    ReflectionTestUtils.setField(notice, "closeAt", dt("2026-12-10T10:00:00"));

    // When
    BidDetail d = BidDetail.from(notice, List.of(), null);

    // Then
    assertThat(d.noticedAt()).isNull();
    assertThat(d.title()).isEqualTo("테스트 공고");
    assertThat(d.closeAt()).isEqualTo(dt("2026-12-10T10:00:00"));
  }

  @Test
  void withWatch를_거쳐도_noticedAt이_유지된다() {
    // Given
    BidNotice notice = withAwardCode(null);
    ReflectionTestUtils.setField(notice, "noticedAt", dt("2026-12-05T14:00:00"));

    // When
    BidDetail d = BidDetail.from(notice, List.of(), null).withWatch(true, "m");

    // Then
    assertThat(d.noticedAt()).isEqualTo(dt("2026-12-05T14:00:00"));
  }
}
