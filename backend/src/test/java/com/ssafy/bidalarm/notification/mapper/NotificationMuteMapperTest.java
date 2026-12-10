package com.ssafy.bidalarm.notification.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-NOTI-04.1 끈 알림 종류 테이블과 매퍼 (H2). */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class NotificationMuteMapperTest {

  private static final LocalDateTime T = LocalDateTime.of(2026, 12, 10, 9, 30, 0);
  private static final long NONE = 999_999_999L;

  @Autowired NotificationMuteMapper mapper;
  @Autowired DataSource dataSource;

  JdbcTemplate jdbc;
  long a;
  long b;

  @BeforeEach
  void setUp() {
    // 테스트 트랜잭션 안에서 넣으므로 끝나면 롤백된다.
    jdbc = new JdbcTemplate(dataSource);
    jdbc.update("INSERT INTO company (name) VALUES ('회사1')");
    long companyId = jdbc.queryForObject("SELECT MAX(id) FROM company", Long.class);
    a = insertMember(companyId);
    b = insertMember(companyId);
  }

  private long insertMember(long companyId) {
    jdbc.update(
        "INSERT INTO member (company_id, email, name, role, status)"
            + " VALUES (?, ?, '회원', 'MEMBER', 'ACTIVE')",
        companyId,
        UUID.randomUUID() + "@test.com");
    return jdbc.queryForObject("SELECT MAX(id) FROM member", Long.class);
  }

  private int muteRows(long memberId) {
    return jdbc.queryForObject(
        "SELECT COUNT(*) FROM notification_mute WHERE member_id = ?", Integer.class, memberId);
  }

  // 1
  @Test
  void 종류를_끄면_한_행이_지금_시각으로_저장된다() {
    // When
    mapper.mute(a, "WATCH_DEADLINE", T);

    // Then
    List<Map<String, Object>> rows =
        jdbc.queryForList("SELECT type, created_at FROM notification_mute WHERE member_id = ?", a);
    assertThat(rows).hasSize(1);
    assertThat(rows.get(0).get("TYPE")).isEqualTo("WATCH_DEADLINE");
    assertThat(((Timestamp) rows.get(0).get("CREATED_AT")).toLocalDateTime()).isEqualTo(T);
  }

  // 2
  @Test
  void 이미_끈_종류를_또_끄면_오류_없이_한_행만_남는다() {
    // Given
    mapper.mute(a, "WATCH_DEADLINE", T);

    // When / Then
    assertThatCode(() -> mapper.mute(a, "WATCH_DEADLINE", T.plusHours(1)))
        .doesNotThrowAnyException();
    assertThat(muteRows(a)).isEqualTo(1);
  }

  // 3
  @Test
  void 끈_종류를_켜면_행이_없어진다() {
    // Given
    mapper.mute(a, "WATCH_DEADLINE", T);

    // When
    mapper.unmute(a, "WATCH_DEADLINE");

    // Then
    assertThat(muteRows(a)).isZero();
  }

  // 4
  @Test
  void 끈_행이_없는데_켜도_오류가_없다() {
    // When / Then
    assertThatCode(() -> mapper.unmute(a, "COMMENT_NEW")).doesNotThrowAnyException();
  }

  // 5
  @Test
  void 내가_끈_종류만_돌려주고_남이_끈_것은_빠진다() {
    // Given
    mapper.mute(a, "MATCH_NEW", T);
    mapper.mute(a, "COMMENT_NEW", T);
    mapper.mute(b, "WATCH_CHANGED", T);

    // When
    List<String> types = mapper.findMutedTypes(a);

    // Then
    assertThat(types).containsExactlyInAnyOrder("MATCH_NEW", "COMMENT_NEW");
  }

  // 6
  @Test
  void 아무것도_안_끈_회원은_빈_목록이다() {
    // When
    List<String> types = mapper.findMutedTypes(a);

    // Then
    assertThat(types).isEmpty();
  }

  // 7
  @Test
  void 없는_회원으로_끄면_외래키_위반이다() {
    // When / Then
    assertThatThrownBy(() -> mapper.mute(NONE, "MATCH_NEW", T))
        .isInstanceOf(DataIntegrityViolationException.class);
  }

  // 8
  @Test
  void 없는_종류_코드로_끄면_체크_위반이다() {
    // When / Then
    assertThatThrownBy(() -> mapper.mute(a, "FOO", T))
        .isInstanceOf(DataIntegrityViolationException.class);
  }

  // 9
  @Test
  void 회원을_지우면_끈_행도_함께_지워진다() {
    // Given
    mapper.mute(a, "MATCH_NEW", T);
    mapper.mute(a, "COMMENT_NEW", T);

    // When
    jdbc.update("DELETE FROM member WHERE id = ?", a);

    // Then
    assertThat(muteRows(a)).isZero();
  }

  // 10 리뷰 반영 (#1271 예진 참고 1): 켜기는 그 회원의 행만 지운다
  @Test
  void 한_회원이_켜도_다른_회원이_끈_같은_종류는_남는다() {
    // Given 두 회원이 같은 종류를 껐다
    mapper.mute(a, "WATCH_CHANGED", T);
    mapper.mute(b, "WATCH_CHANGED", T);

    // When a만 켠다
    mapper.unmute(a, "WATCH_CHANGED");

    // Then
    assertThat(muteRows(a)).isZero();
    assertThat(muteRows(b)).isEqualTo(1);
  }
}
