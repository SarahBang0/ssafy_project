package com.ssafy.bidalarm.bid.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.bid.domain.BidChangeNoteRow;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * FR-AI-06.5 해설 읽기 SQL {@code findByBidNo}를 실제 DB(H2)에서 돈다 (#1185 리뷰 참고 1). 읽기 서비스는 DB 오류를 삼켜 해설을
 * 모두 null로 돌려주므로, 칼럼 이름이 틀어져도 다른 테스트로는 알 수 없다.
 */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class BidChangeNoteFindByBidNoTest {

  @Autowired BidChangeNoteMapper mapper;
  @Autowired DataSource dataSource;

  JdbcTemplate jdbc;

  @BeforeEach
  void setUp() {
    jdbc = new JdbcTemplate(dataSource);
    jdbc.update("DELETE FROM bid_change_note");
  }

  private void note(String bidNo, String ord, String text, String madeAt) {
    jdbc.update(
        "INSERT INTO bid_change_note (bid_no, bid_ord, note_text, made_at) VALUES (?, ?, ?, ?)",
        bidNo,
        ord,
        text,
        madeAt);
  }

  @Test
  void 그_공고의_해설만_네_칸_모두_채워_돌려준다() {
    // Given
    note("R26BK00000065", "001", "마감이 5일 늦어졌습니다.", "2026-12-10 09:00:00");
    note("R26BK00000065", "002", "공고서가 더해졌습니다.", "2026-12-10 09:05:00");
    note("R26BK00000066", "001", "다른 공고 해설", "2026-12-10 09:10:00");

    // When
    List<BidChangeNoteRow> rows =
        mapper.findByBidNo("R26BK00000065").stream()
            .sorted(Comparator.comparing(BidChangeNoteRow::bidOrd))
            .toList();

    // Then
    assertThat(rows)
        .containsExactly(
            new BidChangeNoteRow(
                "R26BK00000065", "001", "마감이 5일 늦어졌습니다.", LocalDateTime.of(2026, 12, 10, 9, 0)),
            new BidChangeNoteRow(
                "R26BK00000065", "002", "공고서가 더해졌습니다.", LocalDateTime.of(2026, 12, 10, 9, 5)));
  }

  @Test
  void 해설이_없는_공고는_빈_목록이다() {
    note("R26BK00000065", "001", "해설", "2026-12-10 09:00:00");

    assertThat(mapper.findByBidNo("R26BK00000099")).isEmpty();
  }
}
