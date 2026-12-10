package com.ssafy.bidalarm.follow.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ssafy.bidalarm.follow.dto.FollowingAgencyItem;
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

/** FR-FOLLOW-03.1 agency_follow 테이블과 매퍼. */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class AgencyFollowMapperTest {

  private static final LocalDateTime T = LocalDateTime.of(2026, 12, 10, 10, 30, 0);
  private static final LocalDateTime T1 = LocalDateTime.of(2026, 12, 10, 9, 0, 0);
  private static final LocalDateTime T2 = LocalDateTime.of(2026, 12, 10, 11, 0, 0);
  private static final long NONE = 999_999_999L;

  @Autowired AgencyFollowMapper mapper;
  @Autowired DataSource dataSource;

  JdbcTemplate jdbc;
  long m1;
  long m2;
  long a1;
  long a2;
  long a3;

  @BeforeEach
  void setUp() {
    jdbc = new JdbcTemplate(dataSource);
    // 테스트 트랜잭션 안에서 넣으므로 끝나면 롤백된다.
    jdbc.update("INSERT INTO company (name) VALUES (?)", "회사1");
    long companyId = jdbc.queryForObject("SELECT MAX(id) FROM company", Long.class);
    m1 = insertMember(companyId);
    m2 = insertMember(companyId);
    a1 = insertAgency("AF-A1", "기관1");
    a2 = insertAgency("AF-A2", "기관2");
    a3 = insertAgency("AF-A3", "기관3");
  }

  private long insertMember(long companyId) {
    jdbc.update(
        "INSERT INTO member (company_id, email, name, role, status) VALUES (?, ?, ?, 'MEMBER', 'ACTIVE')",
        companyId,
        UUID.randomUUID() + "@test.com",
        "회원");
    return jdbc.queryForObject("SELECT MAX(id) FROM member", Long.class);
  }

  private long insertAgency(String code, String name) {
    jdbc.update("INSERT INTO agency (code, name) VALUES (?, ?)", code, name);
    return jdbc.queryForObject("SELECT MAX(id) FROM agency", Long.class);
  }

  private void insertFollow(long memberId, long agencyId, LocalDateTime at) {
    jdbc.update(
        "INSERT INTO agency_follow (member_id, agency_id, created_at) VALUES (?, ?, ?)",
        memberId,
        agencyId,
        Timestamp.valueOf(at));
  }

  private int followRows(long memberId, long agencyId) {
    return jdbc.queryForObject(
        "SELECT COUNT(*) FROM agency_follow WHERE member_id = ? AND agency_id = ?",
        Integer.class,
        memberId,
        agencyId);
  }

  @Test
  @DisplayName("[1] 회원 M1이 기관 A1을 시각 T로 넣으면 agency_follow 1행이 저장된다")
  void 기관_팔로우를_넣으면_한_행이_저장된다() {
    int inserted = mapper.insert(m1, a1, T);

    assertThat(inserted).isEqualTo(1);
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "SELECT member_id, agency_id, created_at FROM agency_follow WHERE member_id = ?", m1);
    assertThat(rows).hasSize(1);
    assertThat(((Number) rows.get(0).get("member_id")).longValue()).isEqualTo(m1);
    assertThat(((Number) rows.get(0).get("agency_id")).longValue()).isEqualTo(a1);
    assertThat(((Timestamp) rows.get(0).get("created_at")).toLocalDateTime()).isEqualTo(T);
  }

  @Test
  @DisplayName("[2] 같은 (M1, A1)을 두 번 넣으면 두 번째가 DuplicateKeyException이다")
  void 같은_기관_팔로우를_두_번_넣으면_중복_예외가_난다() {
    mapper.insert(m1, a1, T);

    assertThatThrownBy(() -> mapper.insert(m1, a1, T)).isInstanceOf(DuplicateKeyException.class);
  }

  @Test
  @DisplayName("[3] M2가 A1, M1이 A2를 넣는 것은 (M1, A1) 뒤에도 된다")
  void 회원이나_기관이_다르면_함께_저장된다() {
    mapper.insert(m1, a1, T);
    mapper.insert(m2, a1, T);
    mapper.insert(m1, a2, T);

    assertThat(followRows(m2, a1)).isEqualTo(1);
    assertThat(followRows(m1, a2)).isEqualTo(1);
  }

  @Test
  @DisplayName("[4] (M1, A1)을 지우면 1을 돌려주고 M2의 A1 행은 그대로다")
  void 팔로우를_지우면_한_행만_지워진다() {
    insertFollow(m1, a1, T);
    insertFollow(m2, a1, T);

    int deleted = mapper.delete(m1, a1);

    assertThat(deleted).isEqualTo(1);
    assertThat(followRows(m1, a1)).isZero();
    assertThat(followRows(m2, a1)).isEqualTo(1);
  }

  @Test
  @DisplayName("[5] 없는 행을 지우면 0을 돌려주고 오류가 없다")
  void 없는_팔로우를_지우면_영을_돌려준다() {
    int deleted = mapper.delete(m1, a1);

    assertThat(deleted).isZero();
  }

  @Test
  @DisplayName("[6] (M1, A1)은 있고 (M1, A2)는 없으면 참과 거짓을 돌려준다")
  void 팔로우_여부를_돌려준다() {
    insertFollow(m1, a1, T);

    assertThat(mapper.exists(m1, a1)).isTrue();
    assertThat(mapper.exists(m1, a2)).isFalse();
  }

  private void prepareList() {
    insertFollow(m1, a1, T1);
    insertFollow(m1, a2, T2);
    insertFollow(m1, a3, T2);
    insertFollow(m2, a1, T2);
  }

  @Test
  @DisplayName("[7] 내 목록은 시각 내림차순(같으면 id 내림차순)으로 내 행만 줄 모양대로 나온다")
  void 내_목록은_최신순이고_내_행만_나온다() {
    prepareList();

    List<FollowingAgencyItem> items = mapper.findMyFollowing(m1, 10, 0);

    assertThat(items)
        .containsExactly(
            new FollowingAgencyItem("AF-A3", "기관3", T2),
            new FollowingAgencyItem("AF-A2", "기관2", T2),
            new FollowingAgencyItem("AF-A1", "기관1", T1));
  }

  @Test
  @DisplayName("[8] offset 1, limit 1이면 A2 한 줄이고 전체 건수는 3이다")
  void 내_목록은_offset과_limit만큼_자르고_전체_건수는_따로_센다() {
    prepareList();

    List<FollowingAgencyItem> items = mapper.findMyFollowing(m1, 1, 1);

    assertThat(items).extracting(FollowingAgencyItem::agencyCode).containsExactly("AF-A2");
    assertThat(mapper.countMyFollowing(m1)).isEqualTo(3);
  }

  @Test
  @DisplayName("[9] 팔로우가 없는 회원은 빈 목록과 건수 0이다")
  void 팔로우가_없으면_빈_목록이다() {
    assertThat(mapper.findMyFollowing(m1, 10, 0)).isEmpty();
    assertThat(mapper.countMyFollowing(m1)).isZero();
  }

  @Test
  @DisplayName("[10] 없는 회원 id나 없는 기관 id로 넣으면 FK 예외다")
  void 없는_회원이나_기관이면_외래키_예외가_난다() {
    assertThatThrownBy(() -> mapper.insert(NONE, a1, T))
        .isInstanceOf(DataIntegrityViolationException.class);
    assertThatThrownBy(() -> mapper.insert(m1, NONE, T))
        .isInstanceOf(DataIntegrityViolationException.class);
  }

  @Test
  @DisplayName("[11] 회원 행을 지우면 그 회원의 팔로우 행도 지워진다")
  void 회원을_지우면_팔로우도_함께_지워진다() {
    insertFollow(m1, a1, T);
    insertFollow(m2, a1, T);

    jdbc.update("DELETE FROM member WHERE id = ?", m1);

    assertThat(followRows(m1, a1)).isZero();
    assertThat(followRows(m2, a1)).isEqualTo(1);
  }
}
