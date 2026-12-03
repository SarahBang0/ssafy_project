package com.ssafy.bidalarm.member.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ssafy.bidalarm.member.mapper.PasswordResetTokenMapper;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HexFormat;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-USER-08.1 재설정 토큰 발급·조회. H2에 김철수(1)·이영희(2), 시계는 2026-12-03 12:00:00 KST. */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class PasswordResetTokenServiceTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final LocalDateTime T1200 = LocalDateTime.of(2026, 12, 3, 12, 0, 0);
  private static final LocalDateTime T1230 = LocalDateTime.of(2026, 12, 3, 12, 30, 0);

  @Autowired PasswordResetTokenMapper mapper;
  @Autowired JdbcTemplate jdbc;

  private MutableClock clock;
  private PasswordResetTokenService service;

  @BeforeEach
  void setUp() {
    jdbc.update("DELETE FROM password_reset_token");
    jdbc.update("DELETE FROM member");
    jdbc.update("DELETE FROM company");
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    insertMember(1, "kim@a.com", "김철수");
    insertMember(2, "lee@a.com", "이영희");
    clock = new MutableClock(T1200);
    service = new PasswordResetTokenService(mapper, clock);
  }

  private void insertMember(long id, String email, String name) {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (?, 10, ?, 'x', ?, 'OWNER', 'ACTIVE')",
        id,
        email,
        name);
  }

  private static String sha256(String raw) {
    try {
      return HexFormat.of()
          .formatHex(
              MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8)));
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }

  private int rowCount(long memberId) {
    return jdbc.queryForObject(
        "SELECT COUNT(*) FROM password_reset_token WHERE member_id = ?", Integer.class, memberId);
  }

  private String hashOf(long memberId) {
    return jdbc.queryForObject(
        "SELECT token_hash FROM password_reset_token WHERE member_id = ?", String.class, memberId);
  }

  private LocalDateTime timeOf(String column, long memberId) {
    return jdbc.queryForObject(
        "SELECT " + column + " FROM password_reset_token WHERE member_id = ?",
        (rs, i) -> rs.getObject(1, LocalDateTime.class),
        memberId);
  }

  // 1
  @Test
  void 발급하면_원문_43자를_돌려주고_해시와_시각만_저장한다() {
    // Given 발급한 적 없는 김철수

    // When
    String raw = service.issue(1L);

    // Then
    assertThat(raw).hasSize(43);
    assertThat(rowCount(1)).isEqualTo(1);
    assertThat(hashOf(1)).isEqualTo(sha256(raw)).hasSize(64);
    assertThat(timeOf("created_at", 1)).isEqualTo(T1200);
    assertThat(timeOf("expires_at", 1)).isEqualTo(T1230);
    assertThat(
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM password_reset_token WHERE token_hash = ?",
                Integer.class,
                raw))
        .isZero();
    assertThat(service.findMemberId(raw)).contains(1L);
  }

  // 2
  @Test
  void 같은_회원이_다시_발급하면_행은_하나이고_이전_원문은_무효이며_다른_회원은_그대로다() {
    // Given 김철수·이영희가 하나씩 발급받음
    String kimOld = service.issue(1L);
    String lee = service.issue(2L);
    String leeHashBefore = hashOf(2);

    // When 60초 제한(08.4)이 지난 뒤 다시 발급
    clock.set(T1200.plusMinutes(1));
    String kimNew = service.issue(1L);

    // Then
    assertThat(kimNew).isNotEqualTo(kimOld);
    assertThat(rowCount(1)).isEqualTo(1);
    assertThat(hashOf(1)).isEqualTo(sha256(kimNew));
    assertThat(service.findMemberId(kimOld)).isEmpty();
    assertThat(service.findMemberId(kimNew)).contains(1L);
    assertThat(rowCount(2)).isEqualTo(1);
    assertThat(hashOf(2)).isEqualTo(leeHashBefore).isEqualTo(sha256(lee));
  }

  // 3
  @Test
  void 만료_1초_전까지만_찾아지고_만료_시각부터는_없다() {
    // Given 12:00:00에 발급
    String raw = service.issue(1L);

    // When / Then
    clock.set(LocalDateTime.of(2026, 12, 3, 12, 29, 59));
    assertThat(service.findMemberId(raw)).contains(1L);
    clock.set(T1230);
    assertThat(service.findMemberId(raw)).isEmpty();
  }

  // 4
  @Test
  void 없는_원문_빈_문자열_null로_찾으면_없고_예외도_없다() {
    // Given 발급된 토큰 있음
    service.issue(1L);

    // When / Then
    assertThat(service.findMemberId("no-such-token")).isEmpty();
    assertThat(service.findMemberId("")).isEmpty();
    assertThat(service.findMemberId(null)).isEmpty();
  }

  // 5
  @Test
  void 마지막_발급_시각은_발급한_회원만_읽히고_안_한_회원은_없다() {
    // Given 김철수만 발급받음
    service.issue(1L);

    // When
    Optional<LocalDateTime> kim = service.findLastIssuedAt(1L);
    Optional<LocalDateTime> lee = service.findLastIssuedAt(2L);

    // Then
    assertThat(kim).contains(T1200);
    assertThat(lee).isEmpty();
  }

  // 6
  @Test
  void 발급_시각의_초_미만은_잘라_저장한다() {
    // Given 시계 12:00:00.700
    clock.set(T1200.withNano(700_000_000));

    // When
    service.issue(1L);

    // Then
    assertThat(timeOf("created_at", 1)).isEqualTo(T1200);
    assertThat(timeOf("expires_at", 1)).isEqualTo(T1230);
  }

  // 7
  @Test
  void 고치기가_0행인데_그사이_다른_요청이_넣으면_중복_키_예외이고_먼저_저장된_행이_그대로다() {
    // Given update는 0행을 돌려주되, 그 직전에 다른 요청이 김철수 행을 넣는다
    String otherHash = sha256("other-request-token");
    PasswordResetTokenMapper racing =
        (PasswordResetTokenMapper)
            Proxy.newProxyInstance(
                PasswordResetTokenMapper.class.getClassLoader(),
                new Class<?>[] {PasswordResetTokenMapper.class},
                (proxy, method, args) -> {
                  if (method.getName().equals("update")) {
                    mapper.insert(1L, otherHash, T1230, T1200);
                    return 0;
                  }
                  try {
                    return method.invoke(mapper, args);
                  } catch (InvocationTargetException e) {
                    throw e.getCause();
                  }
                });
    PasswordResetTokenService racingService = new PasswordResetTokenService(racing, clock);

    // When / Then
    assertThatThrownBy(() -> racingService.issue(1L)).isInstanceOf(DuplicateKeyException.class);
    assertThat(rowCount(1)).isEqualTo(1);
    assertThat(hashOf(1)).isEqualTo(otherHash);
  }

  /** 테스트 중 시각을 바꿀 수 있는 KST 시계. */
  private static final class MutableClock extends Clock {
    private Instant now;

    MutableClock(LocalDateTime kstNow) {
      set(kstNow);
    }

    void set(LocalDateTime kstNow) {
      this.now = kstNow.atZone(KST).toInstant();
    }

    @Override
    public ZoneId getZone() {
      return KST;
    }

    @Override
    public Clock withZone(ZoneId zone) {
      return Clock.fixed(now, zone);
    }

    @Override
    public Instant instant() {
      return now;
    }
  }
}
