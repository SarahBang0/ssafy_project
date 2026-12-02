package com.ssafy.bidalarm.watch.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-MATCH-01.7 사전규격 찜 여부 조회 SQL. */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class WatchedPreSpecNosTest {

  private static final long COMPANY_10 = 7710L;
  private static final long COMPANY_20 = 7720L;
  private static final long OWNER_10 = 7711L;
  private static final long MEMBER_10 = 7712L;
  private static final long OWNER_20 = 7721L;
  private static final String A = "R26BDW0000001";
  private static final String B = "R26BDW0000002";
  private static final String C = "R26BDW0000003";
  private static final String D = "R26BDW0000004";
  private static final String BID = "R26BKW0000001";

  @Autowired WatchMapper watchMapper;
  @Autowired DataSource dataSource;

  JdbcTemplate jdbc;

  @BeforeEach
  void setUp() {
    jdbc = new JdbcTemplate(dataSource);
    jdbc.update("INSERT INTO company (id, name) VALUES (?, '회사10')", COMPANY_10);
    jdbc.update("INSERT INTO company (id, name) VALUES (?, '회사20')", COMPANY_20);
    insertMember(OWNER_10, COMPANY_10, "wps-owner10@test.com", "OWNER");
    insertMember(MEMBER_10, COMPANY_10, "wps-member10@test.com", "MEMBER");
    insertMember(OWNER_20, COMPANY_20, "wps-owner20@test.com", "OWNER");
    for (String no : List.of(A, B, C, D)) {
      jdbc.update(
          "INSERT INTO pre_spec (pre_spec_no, title, raw_json, collected_at)"
              + " VALUES (?, '사업', '{}', '2026-11-28 10:00:00')",
          no);
    }
    jdbc.update("INSERT INTO bid (bid_no) VALUES (?)", BID);
  }

  private void insertMember(long id, long companyId, String email, String role) {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (?, ?, ?, 'unused-hash', '이름', ?, 'ACTIVE')",
        id,
        companyId,
        email,
        role);
  }

  private void watchPreSpec(long companyId, String preSpecNo, long memberId, String gaveUpAt) {
    jdbc.update(
        "INSERT INTO watch (company_id, pre_spec_no, status, gave_up_at, created_by, updated_by)"
            + " VALUES (?, ?, 'PRE_SPEC', ?, ?, ?)",
        companyId,
        preSpecNo,
        gaveUpAt,
        memberId,
        memberId);
  }

  // 케이스 10
  @Test
  @DisplayName("10. 그 회사가 찜한(포기 포함) 사전규격번호만 골라 주고 다른 회사·공고 찜은 섞이지 않는다")
  void 그_회사가_찜한_사전규격번호만_나온다() {
    watchPreSpec(COMPANY_10, A, OWNER_10, null);
    watchPreSpec(COMPANY_10, B, MEMBER_10, "2026-12-01 09:00:00");
    watchPreSpec(COMPANY_20, C, OWNER_20, null);
    jdbc.update(
        "INSERT INTO watch (company_id, bid_no, status, created_by, updated_by)"
            + " VALUES (?, ?, 'NOTICE', ?, ?)",
        COMPANY_10,
        BID,
        OWNER_10,
        OWNER_10);

    List<String> watched = watchMapper.findWatchedPreSpecNos(COMPANY_10, List.of(A, B, C, D));

    assertThat(watched).containsExactlyInAnyOrder(A, B);
  }
}
