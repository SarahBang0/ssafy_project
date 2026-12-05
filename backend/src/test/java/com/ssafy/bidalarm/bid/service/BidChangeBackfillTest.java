package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.verifyNoInteractions;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.bid.domain.CleanedBidNotice;
import com.ssafy.bidalarm.bid.mapper.BidChangeMapper;
import com.ssafy.bidalarm.bid.mapper.BidNoticeMapper;
import com.ssafy.bidalarm.global.client.G2bBidClient;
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
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** FR-DATA-06.5 이미 저장된 공고 모두 계산. H2(MySQL 모드) 통합 테스트. 커밋하는 테스트라 @Transactional을 쓰지 않는다. */
@SpringBootTest
class BidChangeBackfillTest {

  private static final Path SAMPLE_DIR = Path.of("..", "docs", "samples", "bid");
  private static final Path ONE_BID =
      SAMPLE_DIR.resolve("getBidPblancListInfoServc__R26BK01736987.json");
  private static final Path DAY_100 =
      SAMPLE_DIR.resolve("getBidPblancListInfoServc__20261016-day-100.json");
  private static final ObjectMapper MAPPER = new ObjectMapper();

  private static final String NTS = "R26BK01736987";
  private static final String Y = "R26BK01774641";
  private static final String X = "R26BK01774687";

  private static final LocalDateTime OPEN = LocalDateTime.of(2026, 12, 1, 12, 0);
  private static final LocalDateTime REG_0 = LocalDateTime.of(2026, 10, 16, 9, 0);
  private static final LocalDateTime REG_1 = LocalDateTime.of(2026, 10, 16, 10, 0);

  @Autowired BidChangeBackfill backfill;
  @Autowired BidChangeMapper mapper;
  @Autowired BidNoticeMapper noticeMapper;
  @Autowired BidNoticeSaver noticeSaver;
  @Autowired DataSource dataSource;
  @MockitoBean G2bBidClient client;

  final BidNoticeCleaner cleaner = new BidNoticeCleaner();
  JdbcTemplate jdbc;

  @BeforeEach
  void setUp() {
    jdbc = new JdbcTemplate(dataSource);
    clean();
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM bid_notice");
    jdbc.update("DELETE FROM bid");
  }

  private static List<G2bBidNotice> readAll(Path file) throws IOException {
    JsonNode items =
        MAPPER.readTree(Files.readString(file, StandardCharsets.UTF_8)).at("/response/body/items");
    List<G2bBidNotice> result = new ArrayList<>();
    for (JsonNode item : items) {
      Map<String, String> fields = new LinkedHashMap<>();
      item.fields()
          .forEachRemaining(
              e -> fields.put(e.getKey(), e.getValue().isNull() ? null : e.getValue().asText()));
      result.add(new G2bBidNotice(fields, item.toString()));
    }
    return result;
  }

  private void saveSampleFile(Path file) throws IOException {
    for (G2bBidNotice raw : readAll(file)) {
      noticeSaver.save(List.of(cleaner.clean(raw)));
    }
  }

  private void saveNotice(String bidNo, String ord, LocalDateTime registeredAt) {
    CleanedBidNotice notice =
        new CleanedBidNotice(
            bidNo,
            ord,
            null,
            null,
            null,
            "공고",
            null,
            null,
            null,
            null,
            100L,
            200L,
            null,
            LocalDateTime.of(2026, 11, 10, 10, 0),
            OPEN,
            registeredAt,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            "{}");
    noticeSaver.save(List.of(notice));
  }

  private List<Long> ids(String bidNo) {
    return jdbc.queryForList(
        "SELECT id FROM bid_change WHERE bid_no = ? ORDER BY id", Long.class, bidNo);
  }

  private Integer count(String sql) {
    return jdbc.queryForObject(sql, Integer.class);
  }

  // 케이스 1
  @Test
  void 샘플_102행을_저장한_DB에서_두_번_실행하면_변경_여섯건뿐이고_id가_그대로다() throws IOException {
    // Given: 샘플 102행 저장 + 취소 반영
    saveSampleFile(DAY_100);
    saveSampleFile(ONE_BID);
    noticeMapper.markCanceledNotices();
    assertThat(count("SELECT COUNT(*) FROM bid_notice")).isEqualTo(102);
    assertThat(mapper.findBidNosWithMultipleOrds()).containsExactly(NTS, Y, X);

    // When
    backfill.run();
    List<Long> first = ids(NTS);
    backfill.run();

    // Then
    assertThat(count("SELECT COUNT(*) FROM bid_change")).isEqualTo(6);
    assertThat(first).hasSize(6);
    assertThat(ids(NTS)).isEqualTo(first);
    verifyNoInteractions(client);
  }

  // 케이스 2
  @Test
  void 차수가_하나인_공고는_대상이_아니다() {
    // Given
    saveNotice("R26BK00000001", "000", REG_0);

    // When / Then
    assertThat(mapper.findBidNosWithMultipleOrds()).isEmpty();
  }

  // 케이스 2
  @Test
  void 취소된_001이_있는_공고도_대상이다() {
    // Given: 000 + 취소된 001, 그리고 차수 하나짜리
    saveNotice("R26BK00000001", "000", REG_0);
    saveNotice("R26BK00000002", "000", REG_0);
    saveNotice("R26BK00000002", "001", REG_1);
    jdbc.update("UPDATE bid_notice SET status = 'CANCELED' WHERE bid_ord = '001'");

    // When / Then
    assertThat(mapper.findBidNosWithMultipleOrds()).containsExactly("R26BK00000002");
  }

  // 케이스 3 (바깥에 트랜잭션이 생기면 하나의 실패로 나머지 행까지 되돌려진다)
  @Test
  void 실제_계산_하나가_실패해도_예외_없이_끝나고_나머지_공고의_변경_행이_남는다() {
    // Given: 공고 3개의 001은 제목이 다르고, 가운데 공고의 001은 원문을 읽지 못한다
    for (String bidNo : List.of("R26BK00000001", "R26BK00000002", "R26BK00000003")) {
      saveNotice(bidNo, "000", REG_0);
      saveNotice(bidNo, "001", REG_1);
    }
    jdbc.update("UPDATE bid_notice SET title = '바뀐 공고' WHERE bid_ord = '001'");
    jdbc.update(
        "UPDATE bid_notice SET raw_json = '\"문자열\"' FORMAT JSON"
            + " WHERE bid_no = 'R26BK00000002' AND bid_ord = '001'");

    // When / Then
    assertThatCode(() -> backfill.run()).doesNotThrowAnyException();
    assertThat(jdbc.queryForList("SELECT bid_no FROM bid_change ORDER BY bid_no", String.class))
        .containsExactly("R26BK00000001", "R26BK00000003");
  }
}
