package com.ssafy.bidalarm.bid.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.dto.BidAttachment;
import com.ssafy.bidalarm.bid.service.BidAttachmentReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;

/** FR-BID-03.5 첨부 목록 (raw_json). H2 + docs/samples 실제 item. */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class BidAttachmentReaderTest {

  private static final Path DIR = Path.of("..", "docs", "samples", "bid");
  private static final String DAY = "getBidPblancListInfoServc__20261016-day.json";
  private static final String MULTI = "getBidPblancListInfoServc__R26BK01736987.json";
  private static final ObjectMapper OM = new ObjectMapper();

  @Autowired BidNoticeMapper mapper;
  @Autowired DataSource dataSource;

  BidNoticeFixture fixture;
  BidAttachmentReader reader;

  @BeforeEach
  void setUp() {
    fixture = new BidNoticeFixture(dataSource);
    reader = new BidAttachmentReader(mapper, OM);
  }

  private static JsonNode item(String file, String bidNo, String ord) throws IOException {
    JsonNode items =
        OM.readTree(Files.readString(DIR.resolve(file), StandardCharsets.UTF_8))
            .path("response")
            .path("body")
            .path("items");
    for (JsonNode item : items) {
      if (bidNo.equals(item.path("bidNtceNo").asText())
          && ord.equals(item.path("bidNtceOrd").asText())) {
        return item;
      }
    }
    throw new IllegalStateException("샘플에 없음: " + bidNo + "-" + ord);
  }

  private BidNotice latest(String bidNo) {
    return mapper.findLatestByBidNo(bidNo).orElseThrow();
  }

  private static List<BidAttachment> expected(JsonNode item, int count) {
    List<BidAttachment> list = new ArrayList<>();
    for (int n = 1; n <= count; n++) {
      list.add(
          new BidAttachment(
              item.path("ntceSpecFileNm" + n).asText(), item.path("ntceSpecDocUrl" + n).asText()));
    }
    return list;
  }

  @Test
  void 샘플_원본의_첨부_1_3번이_순서대로_나온다() throws IOException {
    JsonNode item = item(DAY, "R26BK01774551", "000");
    fixture.insertWithRawJson("R26BK01774551", "000", item.toString());

    List<BidAttachment> result = reader.read(latest("R26BK01774551"));

    assertThat(result).containsExactlyElementsOf(expected(item, 3));
    assertThat(result.get(0).fileName())
        .isEqualTo("입찰공고(입찰2026-248) 2027 차세대보안리더양성 교육 시설 운영관리.hwp");
    assertThat(result.get(0).url())
        .endsWith("bidPbancNo=R26BK01774551&bidPbancOrd=000&fileType=&fileSeq=1&prcmBsneSeCd=03");
  }

  @Test
  void 차수가_여럿이면_최신_차수의_첨부만_나온다() throws IOException {
    JsonNode ord0 = item(MULTI, "R26BK01736987", "000");
    JsonNode ord1 = item(MULTI, "R26BK01736987", "001");
    fixture.insertWithRawJson("R26BK01736987", "000", ord0.toString());
    fixture.insertWithRawJson("R26BK01736987", "001", ord1.toString());

    List<BidAttachment> result = reader.read(latest("R26BK01736987"));

    assertThat(result).containsExactlyElementsOf(expected(ord1, 4));
  }

  @Test
  void H2에_넣은_raw_json은_JSON_객체_글자로_읽힌다() throws IOException {
    fixture.insertWithRawJson("R26BK01774551", "000", "{\"bidNtceNo\":\"R26BK01774551\"}");
    Long id = latest("R26BK01774551").getId();

    String raw = mapper.findRawJson(id);

    assertThat(raw).startsWith("{");
    assertThat(OM.readTree(raw).isObject()).isTrue();
  }
}
