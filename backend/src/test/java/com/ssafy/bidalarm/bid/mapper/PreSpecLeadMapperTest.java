package com.ssafy.bidalarm.bid.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.bid.domain.FirstNoticeRaw;
import com.ssafy.bidalarm.bid.domain.PreSpecRegistered;
import java.time.LocalDateTime;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-DATA-10.1 「사전규격 ○일 먼저」 재료 읽기 (H2). */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class PreSpecLeadMapperTest {

  private static final String BID = "R26BK01736987";

  @Autowired PreSpecLeadMapper mapper;
  @Autowired DataSource dataSource;

  JdbcTemplate jdbc;
  BidNoticeFixture fixture;

  @BeforeEach
  void setUp() {
    jdbc = new JdbcTemplate(dataSource);
    jdbc.update("DELETE FROM watch WHERE pre_spec_no IS NOT NULL");
    jdbc.update("DELETE FROM pre_spec");
    jdbc.update("DELETE FROM bid_notice");
    jdbc.update("DELETE FROM bid");
    fixture = new BidNoticeFixture(dataSource);
  }

  private void 공고_차수(String ord, String rawJson, String noticedAt) {
    fixture.insertWithRawJson(BID, ord, rawJson);
    jdbc.update(
        "UPDATE bid_notice SET noticed_at = ? WHERE bid_no = ? AND bid_ord = ?",
        noticedAt,
        BID,
        ord);
  }

  private void 사전규격(String preSpecNo, String registeredAt) {
    jdbc.update(
        "INSERT INTO pre_spec (pre_spec_no, title, registered_at, raw_json, collected_at)"
            + " VALUES (?, '사업', ?, '{}' FORMAT JSON, '2026-11-28 10:00:00')",
        preSpecNo,
        registeredAt);
  }

  @Test
  void 정정_차수가_있어도_최초_차수_000_행의_원문과_공고일시를_읽는다() {
    공고_차수("000", "{\"bfSpecRgstNo\":\"R26BD00271850\"}", "2026-09-21 09:00:00");
    공고_차수("001", "{\"bfSpecRgstNo\":\"R26BD00000000\"}", "2026-10-16 09:00:00");

    FirstNoticeRaw first = mapper.findFirstNotice(BID);

    assertThat(first.rawJson()).contains("R26BD00271850").doesNotContain("R26BD00000000");
    assertThat(first.noticedAt()).isEqualTo(LocalDateTime.of(2026, 9, 21, 9, 0));
  }

  @Test
  void 사전규격번호로_등록일시를_읽는다() {
    사전규격("R26BD00271850", "2026-09-07 10:00:00");

    PreSpecRegistered found = mapper.findPreSpec("R26BD00271850");

    assertThat(found.preSpecNo()).isEqualTo("R26BD00271850");
    assertThat(found.registeredAt()).isEqualTo(LocalDateTime.of(2026, 9, 7, 10, 0));
  }

  @Test
  void 최초_차수_행이_없거나_사전규격이_없으면_null이다() {
    공고_차수("001", "{}", "2026-10-16 09:00:00");

    assertThat(mapper.findFirstNotice(BID)).isNull();
    assertThat(mapper.findPreSpec("R26BD99999999")).isNull();
  }
}
