package com.ssafy.bidalarm.member.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-USER-09.3 테스트 공용: 바꿀 수 있는 KST 시계와 H2 행 넣기·읽기. 개인정보는 가짜 값만 쓴다. */
final class MemberPurgeFixtures {

  static final ZoneId KST = ZoneId.of("Asia/Seoul");

  /** 2027-01-01 23:59:59 KST */
  static final Instant JAN_1_END = Instant.parse("2027-01-01T14:59:59Z");

  /** 2027-01-02 00:00:00 KST */
  static final Instant JAN_2_START = Instant.parse("2027-01-01T15:00:00Z");

  /** 행을 넣을 때 쓰는 오래된 고정 updated_at */
  static final LocalDateTime OLD = LocalDateTime.of(2026, 12, 3, 9, 0, 0);

  private MemberPurgeFixtures() {}

  /** 테스트가 시각을 옮길 수 있는 시계. */
  static final class MutableClock extends Clock {
    private volatile Instant instant = JAN_2_START;

    void set(Instant next) {
      this.instant = next;
    }

    @Override
    public ZoneId getZone() {
      return KST;
    }

    @Override
    public Clock withZone(ZoneId zone) {
      return this;
    }

    @Override
    public Instant instant() {
      return instant;
    }
  }

  static void clean(JdbcTemplate jdbc) {
    jdbc.update("DELETE FROM password_reset_token");
    jdbc.update("DELETE FROM refresh_token");
    jdbc.update("DELETE FROM watch");
    jdbc.update("DELETE FROM bid");
    jdbc.update("DELETE FROM company_keyword");
    jdbc.update("DELETE FROM member");
    jdbc.update("DELETE FROM company");
  }

  static void insertCompany(JdbcTemplate jdbc, long id) {
    jdbc.update("INSERT INTO company (id, name) VALUES (?, '가나다건설')", id);
  }

  /** updated_at은 오래된 고정 값이다. 비밀번호 해시는 hash-{id}. */
  static void insertMember(
      JdbcTemplate jdbc,
      long id,
      long companyId,
      String email,
      String name,
      String status,
      LocalDate withdrawnOn) {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status,"
            + " withdrawn_on, updated_at) VALUES (?, ?, ?, ?, ?, 'OWNER', ?, ?, ?)",
        id,
        companyId,
        email,
        "hash-" + id,
        name,
        status,
        withdrawnOn,
        OLD);
  }

  /** 회원의 refresh_token 한 행과 password_reset_token 한 행. */
  static void insertTokens(JdbcTemplate jdbc, long memberId) {
    jdbc.update(
        "INSERT INTO refresh_token (member_id, token_hash, expires_at) VALUES (?, ?, ?)",
        memberId,
        "refresh-" + memberId,
        LocalDateTime.of(2099, 12, 10, 10, 0, 0));
    jdbc.update(
        "INSERT INTO password_reset_token (member_id, token_hash, expires_at, created_at)"
            + " VALUES (?, ?, ?, ?)",
        memberId,
        "reset-" + memberId,
        LocalDateTime.of(2099, 12, 10, 10, 0, 0),
        LocalDateTime.of(2026, 12, 3, 9, 0, 0));
  }

  static void insertWatch(JdbcTemplate jdbc, long companyId, long memberId, String bidNo) {
    jdbc.update("INSERT INTO bid (bid_no) VALUES (?)", bidNo);
    jdbc.update(
        "INSERT INTO watch (company_id, bid_no, status, created_by, updated_by)"
            + " VALUES (?, ?, 'NOTICE', ?, ?)",
        companyId,
        bidNo,
        memberId,
        memberId);
  }

  static void freezeUpdatedAt(JdbcTemplate jdbc, long memberId) {
    jdbc.update("UPDATE member SET updated_at = ? WHERE id = ?", OLD, memberId);
  }

  /** 회원 행 전체(updated_at 포함). 같은지 비교하는 용도. */
  static Map<String, Object> row(JdbcTemplate jdbc, long memberId) {
    return jdbc.queryForMap(
        "SELECT id, company_id, email, password_hash, name, role, status, withdrawn_on,"
            + " updated_at FROM member WHERE id = ?",
        memberId);
  }

  static int refreshTokens(JdbcTemplate jdbc, long memberId) {
    return jdbc.queryForObject(
        "SELECT COUNT(*) FROM refresh_token WHERE member_id = ?", Integer.class, memberId);
  }

  static int resetTokens(JdbcTemplate jdbc, long memberId) {
    return jdbc.queryForObject(
        "SELECT COUNT(*) FROM password_reset_token WHERE member_id = ?", Integer.class, memberId);
  }
}
