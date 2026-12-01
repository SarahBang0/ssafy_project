package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.dto.BidAttachment;
import com.ssafy.bidalarm.bid.mapper.BidNoticeMapper;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.util.ReflectionTestUtils;

/** FR-BID-03.5 첨부 읽기 규칙 (가짜 매퍼). */
@ExtendWith({MockitoExtension.class, OutputCaptureExtension.class})
class BidAttachmentReaderUnitTest {

  @Mock BidNoticeMapper mapper;
  BidAttachmentReader reader;

  @BeforeEach
  void setUp() {
    reader = new BidAttachmentReader(mapper, new ObjectMapper());
  }

  private BidNotice notice(String bidNo, String ord, String rawJson) {
    BidNotice n = new BidNotice();
    ReflectionTestUtils.setField(n, "id", 1L);
    ReflectionTestUtils.setField(n, "bidNo", bidNo);
    ReflectionTestUtils.setField(n, "bidOrd", ord);
    given(mapper.findRawJson(1L)).willReturn(rawJson);
    return n;
  }

  @Test
  void 첨부_키가_없으면_빈_목록() {
    assertThat(reader.read(notice("X", "000", "{\"bidNtceNo\":\"X\"}"))).isEmpty();
  }

  @Test
  void 네번째부터_열번째만_있어도_순서대로_나오고_열한번째는_읽지_않는다() {
    StringBuilder sb = new StringBuilder("{");
    for (int n = 4; n <= 11; n++) {
      sb.append("\"ntceSpecFileNm").append(n).append("\":\"f").append(n).append("\",");
      sb.append("\"ntceSpecDocUrl").append(n).append("\":\"https://u").append(n).append("\",");
    }
    sb.setLength(sb.length() - 1);
    sb.append("}");

    List<BidAttachment> result = reader.read(notice("X", "000", sb.toString()));

    assertThat(result).hasSize(7);
    assertThat(result.get(0)).isEqualTo(new BidAttachment("f4", "https://u4"));
    assertThat(result.get(6)).isEqualTo(new BidAttachment("f10", "https://u10"));
  }

  @Test
  void URL이_빈_칸이면_건너뛴다() {
    String json = "{\"ntceSpecFileNm1\":\"a\",\"ntceSpecDocUrl1\":\"\"}";

    assertThat(reader.read(notice("X", "000", json))).isEmpty();
  }

  @Test
  void URL이_공백뿐이면_건너뛴다() {
    String json = "{\"ntceSpecFileNm1\":\"a\",\"ntceSpecDocUrl1\":\"   \"}";

    assertThat(reader.read(notice("X", "000", json))).isEmpty();
  }

  @Test
  void URL만_있고_파일명이_비면_파일명은_null() {
    String json = "{\"ntceSpecFileNm1\":\"\",\"ntceSpecDocUrl1\":\"https://a\"}";

    assertThat(reader.read(notice("X", "000", json)))
        .containsExactly(new BidAttachment(null, "https://a"));
  }

  @Test
  void 파일명과_URL_앞뒤_공백은_정리한다() {
    String json = "{\"ntceSpecFileNm1\":\"  a.hwp \",\"ntceSpecDocUrl1\":\" https://a  \"}";

    assertThat(reader.read(notice("X", "000", json)))
        .containsExactly(new BidAttachment("a.hwp", "https://a"));
  }

  @Test
  void raw_json이_깨졌으면_빈_목록과_공고번호_차수가_든_WARN_로그(CapturedOutput output) {
    List<BidAttachment> result = reader.read(notice("R26BK00000099", "001", "{깨짐"));

    assertThat(result).isEmpty();
    assertThat(output.getAll()).contains("WARN").contains("R26BK00000099").contains("001");
  }

  @Test
  void JSON_null과_숫자는_빈_칸으로_본다() {
    String json =
        "{\"ntceSpecFileNm1\":null,\"ntceSpecDocUrl1\":\"https://a\","
            + "\"ntceSpecDocUrl2\":null,\"ntceSpecFileNm2\":\"b\","
            + "\"ntceSpecFileNm3\":123,\"ntceSpecDocUrl3\":\"https://c\"}";

    assertThat(reader.read(notice("X", "000", json)))
        .containsExactly(
            new BidAttachment(null, "https://a"), new BidAttachment(null, "https://c"));
  }
}
