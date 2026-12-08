package com.ssafy.bidalarm.prespec.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.prespec.domain.LinkedWatch;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-DATA-10.2 연결 서비스. H2(MySQL 모드) 통합. 커밋하는 테스트라 @Transactional을 쓰지 않는다. */
@SpringBootTest
class PreSpecLinkServiceTest {

  private static final long CO1 = 9210L;
  private static final long CO2 = 9220L;
  private static final long M1 = 9211L;
  private static final long M2 = 9221L;
  private static final String S = "R26BDW9210001";
  private static final String A = "R26BK92100001";
  private static final String B = "R26BK92100002";
  private static final String GAVE_UP = "2026-12-01 09:00:00";

  @Autowired PreSpecLinkService service;
  @Autowired DataSource dataSource;

  JdbcTemplate jdbc;

  @BeforeEach
  void setUp() {
    jdbc = new JdbcTemplate(dataSource);
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (?, '회사1')", CO1);
    jdbc.update("INSERT INTO company (id, name) VALUES (?, '회사2')", CO2);
    insertMember(M1, CO1, "link-m1@test.com");
    insertMember(M2, CO2, "link-m2@test.com");
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM watch WHERE company_id IN (?, ?)", CO1, CO2);
    jdbc.update("DELETE FROM member WHERE id IN (?, ?)", M1, M2);
    jdbc.update("DELETE FROM company WHERE id IN (?, ?)", CO1, CO2);
    jdbc.update("DELETE FROM pre_spec WHERE pre_spec_no = ?", S);
    jdbc.update("DELETE FROM bid_notice WHERE bid_no IN (?, ?)", A, B);
    jdbc.update("DELETE FROM bid WHERE bid_no IN (?, ?)", A, B);
  }

  private void insertMember(long id, long companyId, String email) {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (?, ?, ?, 'unused-hash', '이름', 'OWNER', 'ACTIVE')",
        id,
        companyId,
        email);
  }

  private void insertPreSpec(String bidNoticeNos) {
    jdbc.update(
        "INSERT INTO pre_spec (pre_spec_no, title, bid_notice_nos, raw_json, collected_at)"
            + " VALUES (?, '사업', ?, '{}', '2026-11-28 10:00:00')",
        S,
        bidNoticeNos);
  }

  private void insertFirstNotice(String bidNo) {
    jdbc.update("INSERT INTO bid (bid_no) VALUES (?)", bidNo);
    jdbc.update(
        "INSERT INTO bid_notice (bid_no, bid_ord, title, noticed_at, raw_json, collected_at)"
            + " VALUES (?, '000', '공고', '2026-12-02 09:00:00', '{}', '2026-12-02 10:00:00')",
        bidNo);
  }

  private long watchPreSpec(long companyId, long memberId, String status, String memo) {
    jdbc.update(
        "INSERT INTO watch (company_id, pre_spec_no, status, gave_up_at, memo, created_by,"
            + " updated_by) VALUES (?, ?, ?, ?, ?, ?, ?)",
        companyId,
        S,
        status,
        GAVE_UP,
        memo,
        memberId,
        memberId);
    return jdbc.queryForObject(
        "SELECT id FROM watch WHERE company_id = ? AND pre_spec_no = ?", Long.class, companyId, S);
  }

  private void watchBid(long companyId, long memberId, String bidNo) {
    jdbc.update(
        "INSERT INTO watch (company_id, bid_no, status, created_by, updated_by)"
            + " VALUES (?, ?, 'NOTICE', ?, ?)",
        companyId,
        bidNo,
        memberId,
        memberId);
  }

  private Map<String, Object> row(long watchId) {
    return jdbc.queryForMap(
        "SELECT bid_no, pre_spec_no, status, memo, gave_up_at, updated_by FROM watch WHERE id = ?",
        watchId);
  }

  // 케이스 5
  @Test
  @DisplayName("5. 본공고가 수집되면 찜 행에 bid_no를 채우고 NOTICE로 옮기며 나머지는 그대로 둔다")
  void 본공고가_수집되면_찜_행에_번호를_채우고_공고_단계로_옮긴다() {
    insertPreSpec(A);
    insertFirstNotice(A);
    long watchId = watchPreSpec(CO1, M1, "PRE_SPEC", "메모");

    List<LinkedWatch> linked = service.link();

    Map<String, Object> row = row(watchId);
    assertThat(linked).containsExactly(new LinkedWatch(watchId, CO1, A, S));
    assertThat(row)
        .containsEntry("BID_NO", A)
        .containsEntry("PRE_SPEC_NO", S)
        .containsEntry("STATUS", "NOTICE")
        .containsEntry("MEMO", "메모")
        .containsEntry("UPDATED_BY", M1);
    assertThat(row.get("GAVE_UP_AT")).isNotNull();
  }

  // 케이스 6
  @Test
  @DisplayName("6. PREP 칸에 있던 찜은 bid_no만 채우고 PREP를 그대로 둔다")
  void 준비_단계_찜은_번호만_채우고_단계는_그대로_둔다() {
    insertPreSpec(A);
    insertFirstNotice(A);
    long watchId = watchPreSpec(CO2, M2, "PREP", null);

    service.link();

    assertThat(row(watchId)).containsEntry("BID_NO", A).containsEntry("STATUS", "PREP");
  }

  // 케이스 7
  @Test
  @DisplayName("7. 같은 회사가 그 공고를 이미 찜했으면 그 행은 그대로 두고 반환에서 뺀다")
  void 이미_그_공고를_찜한_회사의_행은_건너뛴다() {
    insertPreSpec(A + "," + B);
    insertFirstNotice(A);
    insertFirstNotice(B);
    watchBid(CO1, M1, A);
    long skipped = watchPreSpec(CO1, M1, "PRE_SPEC", null);
    long other = watchPreSpec(CO2, M2, "PRE_SPEC", null);

    List<LinkedWatch> linked = service.link();

    assertThat(linked).extracting(LinkedWatch::watchId).containsExactly(other);
    assertThat(row(skipped)).containsEntry("BID_NO", null);
    assertThat(row(other)).containsEntry("BID_NO", A);
  }

  // 케이스 8
  @Test
  @DisplayName("8. 같은 회차를 두 번 실행하면 두 번째는 바꾸는 행이 없다")
  void 두_번_실행하면_두_번째는_빈_목록이다() {
    insertPreSpec(A);
    insertFirstNotice(A);
    watchPreSpec(CO1, M1, "PRE_SPEC", null);
    service.link();

    List<LinkedWatch> second = service.link();

    assertThat(second).isEmpty();
  }

  // 케이스 9
  @Test
  @DisplayName("9. 이미 bid_no가 있는 찜 행과 공고만 찜한 행은 대상이 아니다")
  void 이미_연결된_행과_공고만_찜한_행은_대상이_아니다() {
    insertPreSpec(A);
    insertFirstNotice(A);
    insertFirstNotice(B);
    jdbc.update(
        "INSERT INTO watch (company_id, bid_no, pre_spec_no, status, created_by, updated_by)"
            + " VALUES (?, ?, ?, 'NOTICE', ?, ?)",
        CO1,
        B,
        S,
        M1,
        M1);
    watchBid(CO2, M2, A);

    List<LinkedWatch> linked = service.link();

    assertThat(linked).isEmpty();
    assertThat(
            jdbc.queryForObject(
                "SELECT bid_no FROM watch WHERE company_id = ? AND pre_spec_no = ?",
                String.class,
                CO1,
                S))
        .isEqualTo(B);
  }
}
