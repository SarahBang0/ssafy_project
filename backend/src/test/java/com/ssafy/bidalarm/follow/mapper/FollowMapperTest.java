package com.ssafy.bidalarm.follow.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-FOLLOW-01.1 follow 테이블과 매퍼. */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class FollowMapperTest {

  private static final LocalDateTime T = LocalDateTime.of(2026, 12, 5, 10, 30, 0);
  private static final long NONE = 999_999_999L;

  @Autowired FollowMapper mapper;
  @Autowired DataSource dataSource;

  JdbcTemplate jdbc;
  long c2;
  long c3;
  long m1;
  long m2;

  @BeforeEach
  void setUp() {
    jdbc = new JdbcTemplate(dataSource);
    // 테스트 트랜잭션 안에서 넣으므로 끝나면 롤백된다.
    // m1은 c1 소속, m2는 c2 소속이지만 팔로우 대상은 c2·c3이다 (소속과 무관).
    long c1 = insertCompany("회사1");
    c2 = insertCompany("회사2");
    c3 = insertCompany("회사3");
    m1 = insertMember(c1, "ACTIVE");
    m2 = insertMember(c1, "ACTIVE");
  }

  private long insertCompany(String name) {
    jdbc.update("INSERT INTO company (name) VALUES (?)", name);
    return jdbc.queryForObject("SELECT MAX(id) FROM company", Long.class);
  }

  private long insertMember(long companyId, String status) {
    jdbc.update(
        "INSERT INTO member (company_id, email, name, role, status) VALUES (?, ?, ?, 'MEMBER', ?)",
        companyId,
        UUID.randomUUID() + "@test.com",
        "회원",
        status);
    return jdbc.queryForObject("SELECT MAX(id) FROM member", Long.class);
  }

  private void insertFollow(long memberId, long companyId) {
    jdbc.update(
        "INSERT INTO follow (member_id, company_id, created_at) VALUES (?, ?, ?)",
        memberId,
        companyId,
        Timestamp.valueOf(T));
  }

  private int followRows(long memberId, long companyId) {
    return jdbc.queryForObject(
        "SELECT COUNT(*) FROM follow WHERE member_id = ? AND company_id = ?",
        Integer.class,
        memberId,
        companyId);
  }

  @Test
  @DisplayName("[1] 회원 M1이 회사 C2를 시각 T로 넣으면 follow 1행이 member_id·company_id·created_at=T로 저장된다")
  void 팔로우를_넣으면_한_행이_저장된다() {
    int inserted = mapper.insert(m1, c2, T);

    assertThat(inserted).isEqualTo(1);
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "SELECT member_id, company_id, created_at FROM follow WHERE member_id = ?", m1);
    assertThat(rows).hasSize(1);
    assertThat(((Number) rows.get(0).get("member_id")).longValue()).isEqualTo(m1);
    assertThat(((Number) rows.get(0).get("company_id")).longValue()).isEqualTo(c2);
    assertThat(((Timestamp) rows.get(0).get("created_at")).toLocalDateTime()).isEqualTo(T);
  }

  @Test
  @DisplayName("[2] 같은 (M1, C2)를 두 번 넣으면 두 번째가 DuplicateKeyException이고 행은 1개다")
  void 같은_팔로우를_두_번_넣으면_중복_예외가_난다() {
    mapper.insert(m1, c2, T);

    assertThatThrownBy(() -> mapper.insert(m1, c2, T)).isInstanceOf(DuplicateKeyException.class);
    assertThat(followRows(m1, c2)).isEqualTo(1);
  }

  @Test
  @DisplayName("[3] (M1, C2) 뒤에 (M2, C2)와 (M1, C3)도 넣을 수 있어 모두 3행이 된다")
  void 회원이나_회사가_다르면_함께_저장된다() {
    mapper.insert(m1, c2, T);
    mapper.insert(m2, c2, T);
    mapper.insert(m1, c3, T);

    Integer count =
        jdbc.queryForObject(
            "SELECT COUNT(*) FROM follow WHERE member_id IN (?, ?)", Integer.class, m1, m2);
    assertThat(count).isEqualTo(3);
  }

  @Test
  @DisplayName("[4a] 없는 회원 번호로 넣으면 DataIntegrityViolationException이고 행이 없다")
  void 없는_회원으로_넣으면_외래키_예외가_난다() {
    assertThatThrownBy(() -> mapper.insert(NONE, c2, T))
        .isInstanceOf(DataIntegrityViolationException.class);
    assertThat(followRows(NONE, c2)).isZero();
  }

  @Test
  @DisplayName("[4b] 없는 회사 번호로 넣으면 DataIntegrityViolationException이고 행이 없다")
  void 없는_회사로_넣으면_외래키_예외가_난다() {
    assertThatThrownBy(() -> mapper.insert(m1, NONE, T))
        .isInstanceOf(DataIntegrityViolationException.class);
    assertThat(followRows(m1, NONE)).isZero();
  }

  @Test
  @DisplayName("[5] (M1, C2)·(M2, C2)가 있을 때 (M1, C2)를 지우면 1을 돌려주고 (M1, C2)만 없어진다")
  void 팔로우를_지우면_그_행만_없어진다() {
    insertFollow(m1, c2);
    insertFollow(m2, c2);

    int deleted = mapper.delete(m1, c2);

    assertThat(deleted).isEqualTo(1);
    assertThat(followRows(m1, c2)).isZero();
    assertThat(followRows(m2, c2)).isEqualTo(1);
  }

  @Test
  @DisplayName("[6] 없는 (M1, C3)를 지우면 0을 돌려주고 다른 행은 그대로다")
  void 없는_팔로우를_지우면_0을_돌려준다() {
    insertFollow(m1, c2);

    int deleted = mapper.delete(m1, c3);

    assertThat(deleted).isZero();
    assertThat(followRows(m1, c2)).isEqualTo(1);
  }

  @Test
  @DisplayName("[7a] 넣은 (M1, C2)는 있다고 답한다")
  void 넣은_팔로우는_존재한다() {
    insertFollow(m1, c2);

    assertThat(mapper.exists(m1, c2)).isTrue();
  }

  @Test
  @DisplayName("[7b] 안 넣은 (M1, C3)는 없다고 답한다")
  void 넣지_않은_팔로우는_존재하지_않는다() {
    insertFollow(m1, c2);

    assertThat(mapper.exists(m1, c3)).isFalse();
  }

  @Test
  @DisplayName("[7c] 지운 뒤 (M1, C2)는 없다고 답한다")
  void 지운_팔로우는_존재하지_않는다() {
    insertFollow(m1, c2);
    jdbc.update("DELETE FROM follow WHERE member_id = ? AND company_id = ?", m1, c2);

    assertThat(mapper.exists(m1, c2)).isFalse();
  }

  @Test
  @DisplayName("[8] 같은 회사의 ACTIVE 회원 셋이 C2를 팔로우하고 INACTIVE 하나도 팔로우하면 C2 팔로워 수는 1이다")
  void 팔로워_수는_팔로우한_회사_수로_센다_탈퇴한_회원은_뺀다() {
    long active3 = insertMember(m1Company(), "ACTIVE");
    long inactive = insertMember(m1Company(), "INACTIVE");
    insertFollow(m1, c2);
    insertFollow(m2, c2);
    insertFollow(active3, c2);
    insertFollow(inactive, c2);

    assertThat(mapper.countActiveFollowers(c2)).isEqualTo(1);
  }

  @Test
  @DisplayName("[8b] 서로 다른 회사의 ACTIVE 회원 하나씩이 C2를 팔로우하면 C2 팔로워 수는 2이다")
  void 팔로워_수는_다른_회사면_각각_센다() {
    long other = insertMember(c3, "ACTIVE");
    insertFollow(m1, c2);
    insertFollow(other, c2);

    assertThat(mapper.countActiveFollowers(c2)).isEqualTo(2);
  }

  @Test
  @DisplayName("[8c] INACTIVE 회원만 C2를 팔로우하면 C2 팔로워 수는 0이다")
  void 탈퇴한_회원만_팔로우하면_팔로워_수는_0이다() {
    long inactive = insertMember(c3, "INACTIVE");
    insertFollow(inactive, c2);

    assertThat(mapper.countActiveFollowers(c2)).isZero();
  }

  @Test
  @DisplayName("[11a] 회사 C1의 ACTIVE 회원 둘이 각각 C2·C3을 팔로우하면 C1 팔로잉 수는 2이다")
  void 팔로잉_수는_회사_회원들이_팔로우한_회사_수다() {
    insertFollow(m1, c2);
    insertFollow(m2, c3);

    assertThat(mapper.countActiveFollowing(m1Company())).isEqualTo(2);
  }

  @Test
  @DisplayName("[11b] 회사 C1의 ACTIVE 회원 둘이 모두 C2를 팔로우하면 C1 팔로잉 수는 1이다")
  void 같은_회사를_둘이_팔로우해도_팔로잉_수는_1이다() {
    insertFollow(m1, c2);
    insertFollow(m2, c2);

    assertThat(mapper.countActiveFollowing(m1Company())).isEqualTo(1);
  }

  @Test
  @DisplayName("[11c] 회사 C1의 INACTIVE 회원이 C3을 팔로우해도 C1 팔로잉 수에 세지 않는다")
  void 탈퇴한_회원의_팔로우는_팔로잉_수에_세지_않는다() {
    long inactive = insertMember(m1Company(), "INACTIVE");
    insertFollow(m1, c2);
    insertFollow(inactive, c3);

    assertThat(mapper.countActiveFollowing(m1Company())).isEqualTo(1);
  }

  @Test
  @DisplayName("[11d] 팔로우가 없는 회사의 팔로잉 수는 0이다")
  void 팔로우가_없는_회사의_팔로잉_수는_0이다() {
    assertThat(mapper.countActiveFollowing(c3)).isZero();
  }

  @Test
  @DisplayName("[9a] 팔로우가 없는 회사의 팔로워 수는 0이다")
  void 팔로우가_없는_회사의_팔로워_수는_0이다() {
    assertThat(mapper.countActiveFollowers(c3)).isZero();
  }

  @Test
  @DisplayName("[9b] 없는 회사 번호의 팔로워 수는 0이다")
  void 없는_회사의_팔로워_수는_0이다() {
    assertThat(mapper.countActiveFollowers(NONE)).isZero();
  }

  @Test
  @DisplayName("[10a] ACTIVE 회원이 있는 회사는 참이다")
  void 활성_회원이_있는_회사는_참이다() {
    assertThat(mapper.hasActiveMember(m1Company())).isTrue();
  }

  @Test
  @DisplayName("[10b] 회원이 모두 INACTIVE인 회사는 거짓이다")
  void 회원이_모두_탈퇴한_회사는_거짓이다() {
    insertMember(c3, "INACTIVE");

    assertThat(mapper.hasActiveMember(c3)).isFalse();
  }

  @Test
  @DisplayName("[10c] 없는 회사 번호는 거짓이다")
  void 없는_회사는_활성_회원이_없다() {
    assertThat(mapper.hasActiveMember(NONE)).isFalse();
  }

  private long m1Company() {
    return jdbc.queryForObject("SELECT company_id FROM member WHERE id = ?", Long.class, m1);
  }
}
