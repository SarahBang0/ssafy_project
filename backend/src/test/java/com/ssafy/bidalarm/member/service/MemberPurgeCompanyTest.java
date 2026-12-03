package com.ssafy.bidalarm.member.service;

import static com.ssafy.bidalarm.member.service.MemberPurgeFixtures.JAN_2_START;
import static com.ssafy.bidalarm.member.service.MemberPurgeFixtures.OLD;
import static com.ssafy.bidalarm.member.service.MemberPurgeFixtures.clean;
import static com.ssafy.bidalarm.member.service.MemberPurgeFixtures.insertMember;
import static com.ssafy.bidalarm.member.service.MemberPurgeFixtures.insertWatch;
import static com.ssafy.bidalarm.member.service.MemberPurgeFixtures.row;
import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.member.service.MemberPurgeFixtures.MutableClock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-USER-09.4 남은 회원이 없는 회사의 회사명·사업자번호 지우기 (케이스 1~5). H2 + 바꿀 수 있는 KST 시계. */
@SpringBootTest
class MemberPurgeCompanyTest {

  @TestConfiguration
  static class TestBeans {
    @Bean
    @Primary
    MutableClock mutableClock() {
      return new MutableClock();
    }
  }

  private static final LocalDate DEC_3 = LocalDate.of(2026, 12, 3);
  private static final LocalDate DEC_4 = LocalDate.of(2026, 12, 4);

  /** 2027-01-03 00:00:00 KST */
  private static final Instant JAN_3_START = Instant.parse("2027-01-02T15:00:00Z");

  @Autowired JdbcTemplate jdbc;
  @Autowired MutableClock clock;
  @Autowired MemberPurgeService service;

  @BeforeEach
  void setUp() {
    clean(jdbc);
  }

  @AfterEach
  void tearDown() {
    clean(jdbc);
  }

  /** 모든 칸을 채운 회사. updated_at은 오래된 고정 값이다. */
  private void insertFullCompany(long id, String name, String businessNo) {
    jdbc.update(
        "INSERT INTO company (id, name, business_no, region, industry, budget_min, budget_max,"
            + " negotiation_only, updated_at) VALUES (?, ?, ?, '서울', '정보통신', 1000000, 5000000,"
            + " TRUE, ?)",
        id,
        name,
        businessNo,
        OLD);
  }

  private void insertCompanyChildren(long companyId, long memberId, String bidNo) {
    jdbc.update(
        "INSERT INTO company_keyword (company_id, type, keyword) VALUES (?, 'INCLUDE', '정보시스템')",
        companyId);
    jdbc.update(
        "INSERT INTO company_keyword (company_id, type, keyword) VALUES (?, 'EXCLUDE', '청소')",
        companyId);
    jdbc.update(
        "INSERT INTO company_category (company_id, category_name) VALUES (?, '소프트웨어개발')",
        companyId);
    jdbc.update(
        "INSERT INTO company_license (company_id, license_code, license_name)"
            + " VALUES (?, '1468', '정보통신공사업')",
        companyId);
    insertWatch(jdbc, companyId, memberId, bidNo);
    long watchId =
        jdbc.queryForObject(
            "SELECT id FROM watch WHERE company_id = ? AND bid_no = ?",
            Long.class,
            companyId,
            bidNo);
    jdbc.update(
        "INSERT INTO plan_checklist_item (watch_id, title, done, sort_order)"
            + " VALUES (?, '서류 확인', FALSE, 1)",
        watchId);
  }

  private Map<String, Object> companyRow(long id) {
    return jdbc.queryForMap(
        "SELECT id, name, business_no, region, industry, budget_min, budget_max,"
            + " negotiation_only, created_at, updated_at FROM company WHERE id = ?",
        id);
  }

  /** 회사의 자식 행 전부(키워드·분류·면허·찜·준비 목록). 같은지 비교하는 용도. */
  private List<List<Map<String, Object>>> children(long companyId) {
    return List.of(
        jdbc.queryForList(
            "SELECT * FROM company_keyword WHERE company_id = ? ORDER BY id", companyId),
        jdbc.queryForList(
            "SELECT * FROM company_category WHERE company_id = ? ORDER BY id", companyId),
        jdbc.queryForList(
            "SELECT * FROM company_license WHERE company_id = ? ORDER BY id", companyId),
        jdbc.queryForList("SELECT * FROM watch WHERE company_id = ? ORDER BY id", companyId),
        jdbc.queryForList(
            "SELECT p.* FROM plan_checklist_item p JOIN watch w ON p.watch_id = w.id"
                + " WHERE w.company_id = ? ORDER BY p.id",
            companyId));
  }

  /** 탈퇴 회사의 전형: 김철수(id 1)가 2026-12-03에 탈퇴, 회사 10에 혼자. */
  private void withdrawnKimCompany() {
    insertFullCompany(10, "가나다건설", "123-45-67890");
    insertMember(jdbc, 1, 10, "kim@a.com", "김철수", "INACTIVE", DEC_3);
  }

  // 1
  @Test
  void 남은_회원이_없는_회사는_회사명과_사업자번호만_지우고_조건과_자식_행은_그대로다() {
    // Given 김철수 혼자인 회사 10 / 회원이 없는 회사 20 / ACTIVE 회원이 있는 회사 30
    withdrawnKimCompany();
    insertCompanyChildren(10, 1, "R26BK00000001");
    insertFullCompany(20, "회원없는건설", "222-22-22222");
    insertFullCompany(30, "다른건설", "333-33-33333");
    insertMember(jdbc, 3, 30, "park@a.com", "박민수", "ACTIVE", null);
    Map<String, Object> before = companyRow(10);
    List<List<Map<String, Object>>> beforeChildren = children(10);
    Map<String, Object> before20 = companyRow(20);
    Map<String, Object> before30 = companyRow(30);
    clock.set(JAN_2_START);

    // When
    service.purge();

    // Then 이름·사업자번호만 바뀌고 나머지 칸(updated_at 제외)과 자식 행은 그대로
    Map<String, Object> after = companyRow(10);
    assertThat(after.get("name")).isEqualTo("탈퇴한 회사");
    assertThat(after.get("business_no")).isNull();
    Map<String, Object> restBefore = new HashMap<>(before);
    Map<String, Object> restAfter = new HashMap<>(after);
    for (String key : List.of("name", "business_no", "updated_at")) {
      restBefore.remove(key);
      restAfter.remove(key);
    }
    assertThat(restAfter).isEqualTo(restBefore);
    assertThat(children(10)).isEqualTo(beforeChildren);
    assertThat(beforeChildren).allSatisfy(rows -> assertThat(rows).isNotEmpty());
    assertThat(companyRow(20)).isEqualTo(before20);
    assertThat(companyRow(30)).isEqualTo(before30);
  }

  // 2
  @Test
  void 같은_회사에_ACTIVE_회원이_있으면_김철수만_지우고_회사는_그대로다() {
    // Given 회사 10에 김철수(12/3 탈퇴)와 ACTIVE 회원
    withdrawnKimCompany();
    insertMember(jdbc, 2, 10, "lee@a.com", "이영희", "ACTIVE", null);
    Map<String, Object> before = companyRow(10);
    clock.set(JAN_2_START);

    // When
    int purged = service.purge();

    // Then
    assertThat(purged).isEqualTo(1);
    assertThat(row(jdbc, 1).get("email")).isEqualTo("withdrawn-1");
    assertThat(companyRow(10)).isEqualTo(before);
  }

  // 2
  @Test
  void 같은_회사에_12월4일_탈퇴한_회원이_있으면_김철수만_지우고_회사는_그대로다() {
    // Given 회사 10에 김철수(12/3 탈퇴)와 12/4 탈퇴 회원(아직 30일 전)
    withdrawnKimCompany();
    insertMember(jdbc, 2, 10, "choi@a.com", "최지우", "INACTIVE", DEC_4);
    Map<String, Object> before = companyRow(10);
    clock.set(JAN_2_START);

    // When
    int purged = service.purge();

    // Then
    assertThat(purged).isEqualTo(1);
    assertThat(row(jdbc, 1).get("email")).isEqualTo("withdrawn-1");
    assertThat(companyRow(10)).isEqualTo(before);
  }

  // 3
  @Test
  void 마지막_회원을_지우는_날_회사도_함께_지운다() {
    // Given 김철수(12/3)는 1/2에 먼저 지워졌고 회사는 그대로, 최지우(12/4)가 남아 있다
    withdrawnKimCompany();
    insertMember(jdbc, 2, 10, "choi@a.com", "최지우", "INACTIVE", DEC_4);
    clock.set(JAN_2_START);
    assertThat(service.purge()).isEqualTo(1);
    assertThat(companyRow(10).get("name")).isEqualTo("가나다건설");
    clock.set(JAN_3_START);

    // When
    int purged = service.purge();

    // Then
    assertThat(purged).isEqualTo(1);
    assertThat(row(jdbc, 2).get("email")).isEqualTo("withdrawn-2");
    Map<String, Object> after = companyRow(10);
    assertThat(after.get("name")).isEqualTo("탈퇴한 회사");
    assertThat(after.get("business_no")).isNull();
  }

  // 4
  @Test
  void 회원은_이미_지워졌고_회사_정보만_남은_회사도_지운다() {
    // Given 회원 정보는 09.3으로 이미 지워졌고 회사 정보는 그대로
    insertFullCompany(10, "가나다건설", "123-45-67890");
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status,"
            + " withdrawn_on, updated_at) VALUES (1, 10, 'withdrawn-1', '', '탈퇴한 회원', 'OWNER',"
            + " 'INACTIVE', ?, ?)",
        DEC_3,
        OLD);
    clock.set(JAN_2_START);

    // When
    int purged = service.purge();

    // Then 지운 회원은 없고 회사만 지운다
    assertThat(purged).isZero();
    Map<String, Object> after = companyRow(10);
    assertThat(after.get("name")).isEqualTo("탈퇴한 회사");
    assertThat(after.get("business_no")).isNull();
  }

  // 5
  @Test
  void 이미_지운_회사를_다시_지우면_0이고_값과_updated_at이_그대로다() {
    // Given 첫 실행에서 회사가 지워졌고, updated_at을 오래된 고정 값으로 되돌려 둠
    withdrawnKimCompany();
    clock.set(JAN_2_START);
    assertThat(service.purge()).isEqualTo(1);
    assertThat(companyRow(10).get("name")).isEqualTo("탈퇴한 회사");
    jdbc.update("UPDATE company SET updated_at = ? WHERE id = 10", OLD);
    Map<String, Object> before = companyRow(10);

    // When
    int purged = service.purge();

    // Then
    assertThat(purged).isZero();
    assertThat(companyRow(10)).isEqualTo(before);
  }
}
