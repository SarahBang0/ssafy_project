package com.ssafy.bidalarm.agency.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-REVIEW-01.5 이미 저장된 공고에서 agency 채우기 (케이스 1~7). */
@SpringBootTest
class AgencyFillFromNoticesTest {

  @Autowired AgencyMapper mapper;
  @Autowired DataSource dataSource;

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
    jdbc.update("DELETE FROM agency");
    jdbc.update("DELETE FROM bid_notice");
    jdbc.update("DELETE FROM bid");
  }

  private void notice(String bidNo, String ord, String code, String name, String noticedAt) {
    jdbc.update(
        "INSERT INTO bid (bid_no) SELECT ? WHERE NOT EXISTS (SELECT 1 FROM bid WHERE bid_no = ?)",
        bidNo,
        bidNo);
    jdbc.update(
        "INSERT INTO bid_notice (bid_no, bid_ord, status, title, demand_agency_code,"
            + " demand_agency_name, noticed_at, raw_json, collected_at)"
            + " VALUES (?, ?, 'ACTIVE', ?, ?, ?, ?, '{}', '2026-11-28 10:00:00')",
        bidNo,
        ord,
        "제목 " + bidNo + "-" + ord,
        code,
        name,
        noticedAt);
  }

  private Map<String, String> agencies() {
    Map<String, String> result = new java.util.TreeMap<>();
    for (Map<String, Object> row : jdbc.queryForList("SELECT code, name FROM agency")) {
      result.put((String) row.get("code"), (String) row.get("name"));
    }
    return result;
  }

  private String nameOf(String code) {
    List<String> names =
        jdbc.queryForList("SELECT name FROM agency WHERE code = ?", String.class, code);
    return names.isEmpty() ? null : names.get(0);
  }

  // 1
  @Test
  void 같은_코드의_차수_둘이면_공고시각이_이른_차수의_이름이_들어간다() {
    // Given: 000이 더 늦은 시각
    notice("R26BK0001", "000", "X1", "늦은", "2026-12-02 10:00:00");
    notice("R26BK0001", "001", "X1", "이른", "2026-12-01 10:00:00");

    // When
    mapper.fillFromNotices();

    // Then
    assertThat(agencies()).containsExactly(Map.entry("X1", "이른"));
  }

  // 2-a
  @Test
  void 공고시각이_같으면_공고번호가_앞선_공고의_이름이_들어간다() {
    // Given: 뒤 공고번호를 먼저 넣는다
    notice("R26BK0002", "000", "X2", "뒤 공고", "2026-12-01 10:00:00");
    notice("R26BK0001", "000", "X2", "앞 공고", "2026-12-01 10:00:00");

    // When
    mapper.fillFromNotices();

    // Then
    assertThat(nameOf("X2")).isEqualTo("앞 공고");
  }

  // 2-b
  @Test
  void 공고시각과_공고번호가_같으면_차수가_앞선_이름이_들어간다() {
    // Given: 001을 먼저 넣는다
    notice("R26BK0003", "001", "X3", "001 이름", "2026-12-01 10:00:00");
    notice("R26BK0003", "000", "X3", "000 이름", "2026-12-01 10:00:00");

    // When
    mapper.fillFromNotices();

    // Then
    assertThat(nameOf("X3")).isEqualTo("000 이름");
  }

  // 3
  @Test
  void 공고시각이_NULL인_차수는_공고번호가_앞서도_맨_뒤다() {
    // Given
    notice("R26BK0001", "000", "X4", "시각 없음", null);
    notice("R26BK0002", "000", "X4", "시각 있음", "2026-12-01 10:00:00");

    // When
    mapper.fillFromNotices();

    // Then
    assertThat(nameOf("X4")).isEqualTo("시각 있음");
  }

  // 4
  @Test
  void agency에_이미_있는_코드는_그대로_두고_없는_코드만_넣는다() {
    // Given
    jdbc.update("INSERT INTO agency (code, name) VALUES ('X1', '옛 이름')");
    notice("R26BK0001", "000", "X1", "공고의 이름", "2026-12-01 10:00:00");
    notice("R26BK0002", "000", "X5", "새 기관", "2026-12-01 10:00:00");

    // When
    int inserted = mapper.fillFromNotices();

    // Then
    assertThat(agencies()).containsExactly(Map.entry("X1", "옛 이름"), Map.entry("X5", "새 기관"));
    assertThat(inserted).isEqualTo(1);
  }

  // 5
  @Test
  void 두_번_채워도_행_수와_이름이_같고_두_번째는_0을_돌려준다() {
    // Given
    notice("R26BK0001", "000", "X1", "늦은", "2026-12-02 10:00:00");
    notice("R26BK0001", "001", "X1", "이른", "2026-12-01 10:00:00");
    assertThat(mapper.fillFromNotices()).isEqualTo(1);
    Map<String, String> first = agencies();

    // When
    int second = mapper.fillFromNotices();

    // Then
    assertThat(first).containsExactly(Map.entry("X1", "이른"));
    assertThat(agencies()).isEqualTo(first);
    assertThat(second).isZero();
  }

  // 6
  @Test
  void 코드가_NULL이거나_빈_값인_공고는_건너뛰고_이름이_NULL이면_코드를_이름으로_쓴다() {
    // Given
    notice("R26BK0001", "000", null, "코드 NULL", "2026-12-01 10:00:00");
    notice("R26BK0002", "000", "", "코드 빈 값", "2026-12-01 10:00:00");
    notice("R26BK0003", "000", "X6", null, "2026-12-01 10:00:00");

    // When
    mapper.fillFromNotices();

    // Then
    assertThat(agencies()).containsExactly(Map.entry("X6", "X6"));
  }

  // 6-b (#756 리뷰 참고 2)
  @Test
  void 코드가_공백뿐인_공고는_건너뛴다() {
    // Given: 수집은 공백뿐을 NULL로 저장하지만, 손으로 넣은 행이 있어도 01.1과 같게 거른다
    notice("R26BK0001", "000", "   ", "공백 코드", "2026-12-01 10:00:00");
    notice("R26BK0002", "000", "X7", "정상기관", "2026-12-01 10:00:00");

    // When
    mapper.fillFromNotices();

    // Then
    assertThat(agencies()).containsExactly(Map.entry("X7", "정상기관"));
  }

  // 7
  @Test
  void 대소문자만_다른_코드는_서로_다른_두_행이다() {
    // 주의: H2는 원래 대소문자를 구분하므로 MySQL의 bin 묶기(utf8mb4_bin)를 증명하지 못한다.
    // MySQL에서 ABC·abc가 두 행으로 남는지 따로 확인한다.
    // Given
    notice("R26BK0001", "000", "ABC", "대문자", "2026-12-01 10:00:00");
    notice("R26BK0002", "000", "abc", "소문자", "2026-12-01 10:00:00");

    // When
    mapper.fillFromNotices();

    // Then
    assertThat(agencies()).containsExactly(Map.entry("ABC", "대문자"), Map.entry("abc", "소문자"));
  }
}
